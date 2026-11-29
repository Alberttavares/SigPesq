package com.sigpesq.api.service;

import com.sigpesq.api.model.ProducaoCientifica;
import com.sigpesq.api.repository.ProducaoCientificaRepository;
import com.sigpesq.api.repository.VinculoParticipanteProducaoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ProducaoCientificaService {

    private final ProducaoCientificaRepository producaoCientificaRepository;
    private final VinculoParticipanteProducaoRepository vinculoParticipanteProducaoRepository;

    public ProducaoCientificaService(
            ProducaoCientificaRepository producaoCientificaRepository,
            VinculoParticipanteProducaoRepository vinculoParticipanteProducaoRepository
    ) {
        this.producaoCientificaRepository = producaoCientificaRepository;
        this.vinculoParticipanteProducaoRepository = vinculoParticipanteProducaoRepository;
    }

    public List<ProducaoCientifica> listarTodas() {
        return producaoCientificaRepository.listarTodas();
    }

    public ProducaoCientifica buscarPorId(int id) {
        return producaoCientificaRepository.buscarPorId(id);
    }

    public List<ProducaoCientifica> buscarPorProjeto(String codigoProjeto) {
        return producaoCientificaRepository.buscarPorProjeto(codigoProjeto);
    }

    @Transactional
    public void salvar(ProducaoCientifica p) {
        producaoCientificaRepository.salvar(p);
    }

    @Transactional
    public int atualizar(int id, ProducaoCientifica pc) {
        return producaoCientificaRepository.atualizar(id, pc);
    }

    @Transactional
    public boolean deletar(int id) {
        int linhasAfetadas = producaoCientificaRepository.deletar(id);
        if (linhasAfetadas == 0) {
            return false;
        }

        vinculoParticipanteProducaoRepository.desativarPorProducao(id);
        return true;
    }
}
