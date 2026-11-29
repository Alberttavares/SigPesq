package com.sigpesq.api.service;

import com.sigpesq.api.model.Financiamento;
import com.sigpesq.api.repository.FinanciamentoRepository;
import com.sigpesq.api.repository.VinculoFinanciamentoProjetoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class FinanciamentoService {

    private final FinanciamentoRepository financiamentoRepository;
    private final VinculoFinanciamentoProjetoRepository vinculoFinanciamentoProjetoRepository;

    public FinanciamentoService(
            FinanciamentoRepository financiamentoRepository,
            VinculoFinanciamentoProjetoRepository vinculoFinanciamentoProjetoRepository
    ) {
        this.financiamentoRepository = financiamentoRepository;
        this.vinculoFinanciamentoProjetoRepository = vinculoFinanciamentoProjetoRepository;
    }

    public List<Financiamento> listarTodos() {
        return financiamentoRepository.listarTodos();
    }

    public Financiamento buscarPorId(int id) {
        return financiamentoRepository.buscarPorId(id);
    }

    @Transactional
    public Financiamento salvar(Financiamento f) {
        return financiamentoRepository.salvar(f);
    }

    @Transactional
    public int atualizar(int id, Financiamento f) {
        return financiamentoRepository.atualizar(id, f);
    }

    @Transactional
    public boolean deletar(int id) {
        int linhasAfetadas = financiamentoRepository.deletar(id);
        if (linhasAfetadas == 0) {
            return false;
        }

        vinculoFinanciamentoProjetoRepository.desativarPorFinanciamento(id);
        return true;
    }
}
