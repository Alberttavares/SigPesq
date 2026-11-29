import type { TipoParticipante } from './types';

// Docente e Administrador podem cadastrar, editar e excluir.
// Discente e Técnico apenas visualizam os dados.
export function podeGerenciar(tipo: TipoParticipante): boolean {
  return tipo === 'P' || tipo === 'D';
}

// Tipos disponíveis no cadastro público (Administrador é criado direto no banco).
export const TIPOS_CADASTRO_PUBLICO: TipoParticipante[] = ['P', 'A', 'T'];
