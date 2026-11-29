package com.sigpesq.api.service;

import com.sigpesq.api.model.Projeto;
import com.sigpesq.api.repository.ProducaoCientificaRepository;
import com.sigpesq.api.repository.ProjetoRepository;
import com.sigpesq.api.repository.VinculoFinanciamentoProjetoRepository;
import com.sigpesq.api.repository.VinculoParticipacaoProjetoRepository;
import com.sigpesq.api.repository.VinculoParticipanteProducaoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ProjetoService {

    private final ProjetoRepository projetoRepository;
    private final ProducaoCientificaRepository producaoCientificaRepository;
    private final VinculoParticipacaoProjetoRepository vinculoParticipacaoProjetoRepository;
    private final VinculoFinanciamentoProjetoRepository vinculoFinanciamentoProjetoRepository;
    private final VinculoParticipanteProducaoRepository vinculoParticipanteProducaoRepository;

    public ProjetoService(
            ProjetoRepository projetoRepository,
            ProducaoCientificaRepository producaoCientificaRepository,
            VinculoParticipacaoProjetoRepository vinculoParticipacaoProjetoRepository,
            VinculoFinanciamentoProjetoRepository vinculoFinanciamentoProjetoRepository,
            VinculoParticipanteProducaoRepository vinculoParticipanteProducaoRepository
    ) {
        this.projetoRepository = projetoRepository;
        this.producaoCientificaRepository = producaoCientificaRepository;
        this.vinculoParticipacaoProjetoRepository = vinculoParticipacaoProjetoRepository;
        this.vinculoFinanciamentoProjetoRepository = vinculoFinanciamentoProjetoRepository;
        this.vinculoParticipanteProducaoRepository = vinculoParticipanteProducaoRepository;
    }

    public List<Projeto> listarTodos() {
        return projetoRepository.listarTodos();
    }

    public Projeto buscarPorCodigo(String codigo) {
        return projetoRepository.buscarPorCodigo(codigo);
    }

    public List<Projeto> buscarPorCoordenador(String cpfCoordenador) {
        return projetoRepository.buscarPorCoordenador(cpfCoordenador);
    }

    @Transactional
    public void salvar(Projeto p) {
        projetoRepository.salvar(p);
    }

    @Transactional
    public int atualizar(String codigo, Projeto p) {
        return projetoRepository.atualizar(codigo, p);
    }

    @Transactional
    public boolean deletar(String codigo) {
        int linhasAfetadas = projetoRepository.deletar(codigo);
        if (linhasAfetadas == 0) {
            return false;
        }

        vinculoParticipanteProducaoRepository.desativarPorProjeto(codigo);
        producaoCientificaRepository.desativarPorProjeto(codigo);
        vinculoParticipacaoProjetoRepository.desativarPorProjeto(codigo);
        vinculoFinanciamentoProjetoRepository.desativarPorProjeto(codigo);
        return true;
    }
}
