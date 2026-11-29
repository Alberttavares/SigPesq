import axios from 'axios';

export const apiClient = axios.create({
  baseURL: (process.env.NEXT_PUBLIC_API_BASE_URL || 'http://localhost:8080/api').replace(/\/+$/, ''),
  timeout: 15000,
  headers: { Accept: 'application/json, text/plain' },
});

let solicitanteCpfAtual: string | null = null;
let unauthorizedHandler: (() => void) | null = null;

/**
 * Define (ou limpa) o CPF do usuário autenticado enviado automaticamente
 * no cabeçalho `X-Solicitante-Cpf` das requisições protegidas.
 */
export function setSolicitanteCpf(cpf?: string | null): void {
  const digits = (cpf ?? '').replace(/\D/g, '');
  solicitanteCpfAtual = digits.length === 11 ? digits : null;
}

export function getSolicitanteCpf(): string | null {
  return solicitanteCpfAtual;
}

/**
 * Registra um callback opcional acionado quando a API responde 401 fora do login.
 */
export function setOnUnauthorized(handler: (() => void) | null): void {
  unauthorizedHandler = handler;
}

/**
 * Limpa os dados de sessão/autenticação em memória e no armazenamento do navegador.
 */
export function clearAuthSession(): void {
  setSolicitanteCpf(null);
  if (typeof window !== 'undefined') {
    try {
      window.localStorage?.clear();
      window.sessionStorage?.clear();
    } catch {
      // Ignora falhas de acesso ao storage em contextos restritos.
    }
  }
}

apiClient.interceptors.request.use(config => {
  if (solicitanteCpfAtual) {
    const hasHeader = typeof config.headers?.has === 'function'
      ? config.headers.has('X-Solicitante-Cpf')
      : Boolean(config.headers?.['X-Solicitante-Cpf']);
    if (!hasHeader) {
      if (typeof config.headers?.set === 'function') {
        config.headers.set('X-Solicitante-Cpf', solicitanteCpfAtual);
      } else {
        config.headers['X-Solicitante-Cpf'] = solicitanteCpfAtual;
      }
    }
  }
  return config;
});

apiClient.interceptors.response.use(
  response => response,
  error => {
    if (axios.isAxiosError(error) && error.response?.status === 401) {
      const requestUrl = error.config?.url ?? '';
      const isLoginRequest = /(?:^|\/)auth\/login(?:\?|$)/i.test(requestUrl);
      if (!isLoginRequest) {
        clearAuthSession();
        unauthorizedHandler?.();
        if (typeof window !== 'undefined' && window.location.pathname !== '/login') {
          // Interceptor HTTP roda fora da árvore React; redireciona diretamente para reiniciar a sessão.
          // eslint-disable-next-line @next/next/no-location-assign-relative-destination
          window.location.href = '/login';
        }
      }
    }
    return Promise.reject(error);
  },
);

export function getApiErrorMessage(error: unknown): string {
  if (axios.isAxiosError(error)) {
    const body: unknown = error.response?.data;
    if (typeof body === 'string' && body.trim() && !body.trim().startsWith('<')) return body.trim();
    // Erros de validação (HTTP 400/422) chegam como { campo: mensagem } ou { message / erro }.
    if (body && typeof body === 'object' && !Array.isArray(body)) {
      const record = body as Record<string, unknown>;
      for (const key of ['message', 'erro'] as const) {
        const value = record[key];
        if (typeof value === 'string' && value.trim() !== '') return value.trim();
      }
      const messages = Object.values(record).filter((v): v is string => typeof v === 'string' && v.trim() !== '');
      if (messages.length) return messages.join(' ');
    }
    if (error.response?.status === 401) return 'Sua sessão expirou ou o usuário foi desativado. Faça login novamente.';
    if (error.response?.status === 404) return 'Registro não encontrado. Atualize a página e tente novamente.';
    if (error.response?.status === 409) return 'A operação conflita com um registro ou vínculo existente.';
    if (error.code === 'ECONNABORTED') return 'A API demorou para responder. Confira o resultado antes de repetir a operação.';
    if (!error.response) return 'Não foi possível conectar à API. Verifique se o back-end está ativo e acessível.';
    return `A API não conseguiu concluir a operação (HTTP ${error.response.status}).`;
  }
  return error instanceof Error ? error.message : 'Não foi possível concluir a operação.';
}
