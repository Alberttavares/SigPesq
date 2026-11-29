package com.sigpesq.api.service;

import com.sigpesq.api.exception.ConflitoExclusaoException;
import com.sigpesq.api.model.Participante;
import com.sigpesq.api.repository.ParticipanteRepository;
import com.sigpesq.api.repository.ProjetoRepository;
import com.sigpesq.api.repository.VinculoParticipacaoProjetoRepository;
import com.sigpesq.api.repository.VinculoParticipanteProducaoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ParticipanteService {

    private final ParticipanteRepository participanteRepository;
    private final ProjetoRepository projetoRepository;
    private final VinculoParticipacaoProjetoRepository vinculoParticipacaoProjetoRepository;
    private final VinculoParticipanteProducaoRepository vinculoParticipanteProducaoRepository;

    public ParticipanteService(
            ParticipanteRepository participanteRepository,
            ProjetoRepository projetoRepository,
            VinculoParticipacaoProjetoRepository vinculoParticipacaoProjetoRepository,
            VinculoParticipanteProducaoRepository vinculoParticipanteProducaoRepository
    ) {
        this.participanteRepository = participanteRepository;
        this.projetoRepository = projetoRepository;
        this.vinculoParticipacaoProjetoRepository = vinculoParticipacaoProjetoRepository;
        this.vinculoParticipanteProducaoRepository = vinculoParticipanteProducaoRepository;
    }

    public boolean isAdministrador(String cpf) {
        return participanteRepository.isAdministrador(cpf);
    }

    public Participante autenticar(String cpf, String senha) {
        return participanteRepository.autenticar(cpf, senha);
    }

    public List<Participante> listarTodos() {
        return participanteRepository.listarTodos();
    }

    public Participante buscarPorCpf(String cpf) {
        return participanteRepository.buscarPorCpf(cpf);
    }

    @Transactional
    public void salvar(Participante p) {
        participanteRepository.salvar(p);
    }

    @Transactional
    public int atualizar(String cpf, Participante p) {
        return participanteRepository.atualizar(cpf, p);
    }

    @Transactional
    public boolean deletar(String cpf) {
        if (!participanteRepository.existeAtivo(cpf)) {
            return false;
        }

        if (projetoRepository.contarAtivosPorCoordenador(cpf) > 0) {
            throw new ConflitoExclusaoException(
                    "Não é possível excluir o participante pois ele coordena um ou mais projetos ativos."
            );
        }

        vinculoParticipacaoProjetoRepository.desativarPorParticipante(cpf);
        vinculoParticipanteProducaoRepository.desativarPorParticipante(cpf);
        return participanteRepository.deletar(cpf) > 0;
    }
}
