import axios from 'axios';
import type { AxiosInstance } from 'axios';
import type { TipoParticipante, UsuarioAutenticado } from '../Utils/types';
import { TIPOS_CADASTRO_PUBLICO } from '../Utils/permissions';
import type { ParticipanteDTO } from './contracts';
import { apiClient } from './http';
import { normalizeCpf } from './research';

// Chamado pela mesma origem do front-end; o Next encaminha para /api/auth (ver next.config.mjs).
export const authClient = axios.create({
  baseURL: '/api-auth',
  timeout: 15000,
  headers: { Accept: 'application/json, text/plain' },
});

export const LOGIN_INVALIDO = 'CPF ou senha incorretos. Tente novamente.';

const TIPOS_VALIDOS: TipoParticipante[] = ['D', 'P', 'A', 'T'];

type LoginPayload =
  | ParticipanteDTO
  | { participante?: ParticipanteDTO; usuario?: ParticipanteDTO };

function extrairParticipante(payload: LoginPayload): ParticipanteDTO {
  if (payload && typeof payload === 'object') {
    if ('participante' in payload && payload.participante) return payload.participante;
    if ('usuario' in payload && payload.usuario) return payload.usuario;
  }
  return payload as ParticipanteDTO;
}

function toUsuario(payload: LoginPayload): UsuarioAutenticado {
  const data = extrairParticipante(payload);
  const tipo = String(data?.tipo ?? '').trim().toUpperCase() as TipoParticipante;

  if (!data?.cpf || !data?.nome || !TIPOS_VALIDOS.includes(tipo)) {
    throw new Error('A API retornou dados de usuário inválidos no login.');
  }

  return {
    cpf: data.cpf,
    nome: data.nome,
    email: data.emailInstitucional,
    tipo,
  };
}

export interface CadastroParticipante {
  nome: string;
  email: string;
  cpf: string;
  tipo: TipoParticipante;
  senha: string;
}

export function createAuthService(auth: AxiosInstance = authClient, api: AxiosInstance = apiClient) {
  // POST /api-auth/login (proxy para POST /api/auth/login) com { cpf, senha }. 401 = credenciais inválidas.
  async function login(cpf: string, senha: string): Promise<UsuarioAutenticado> {
    const body = { cpf: normalizeCpf(cpf), senha };
    try {
      const { data } = await auth.post<LoginPayload>('/login', body);
      return toUsuario(data);
    } catch (error) {
      if (axios.isAxiosError(error)) {
        const status = error.response?.status;
        if (status === 401) throw new Error(LOGIN_INVALIDO);
        if (status === 400 || status === 422) {
          throw new Error('Dados de login inválidos. Verifique o CPF e a senha informados.');
        }
        if (!error.response || (status !== undefined && status >= 500)) {
          throw new Error('Não foi possível concluir o login. Verifique se o back-end está ativo e tente novamente.');
        }
      }
      throw error;
    }
  }

  // POST /api/participantes com senha. O tipo Administrador (D) não é aceito no cadastro público.
  async function cadastrar(input: CadastroParticipante): Promise<string> {
    if (!TIPOS_CADASTRO_PUBLICO.includes(input.tipo)) {
      throw new Error('Selecione um tipo de participante válido.');
    }
    const cpf = normalizeCpf(input.cpf);
    await api.post<string>('/participantes', {
      cpf,
      nome: input.nome,
      emailInstitucional: input.email,
      tipo: input.tipo,
      senha: input.senha,
    });
    return cpf;
  }

  return { login, cadastrar };
}

export const authService = createAuthService();