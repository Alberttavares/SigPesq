package com.sigpesq.api;

import com.sigpesq.api.exception.ConflitoExclusaoException;
import com.sigpesq.api.repository.*;
import com.sigpesq.api.service.*;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SoftDeleteServicesTest {

    @Test
    void excluirParticipanteBloqueadoQuandoCoordenaProjetoAtivo() {
        ParticipanteRepository partRepo = mock(ParticipanteRepository.class);
        ProjetoRepository projRepo = mock(ProjetoRepository.class);
        VinculoParticipacaoProjetoRepository vPartProj = mock(VinculoParticipacaoProjetoRepository.class);
        VinculoParticipanteProducaoRepository vPartProd = mock(VinculoParticipanteProducaoRepository.class);

        ParticipanteService service = new ParticipanteService(partRepo, projRepo, vPartProj, vPartProd);

        when(partRepo.existeAtivo("11144477735")).thenReturn(true);
        when(projRepo.contarAtivosPorCoordenador("11144477735")).thenReturn(2);

        assertThrows(ConflitoExclusaoException.class, () -> service.deletar("11144477735"));
        verify(partRepo, never()).deletar(anyString());
        verify(vPartProj, never()).desativarPorParticipante(anyString());
        verify(vPartProd, never()).desativarPorParticipante(anyString());
    }

    @Test
    void excluirParticipantePropagaParaVinculosEProducoes() {
        ParticipanteRepository partRepo = mock(ParticipanteRepository.class);
        ProjetoRepository projRepo = mock(ProjetoRepository.class);
        VinculoParticipacaoProjetoRepository vPartProj = mock(VinculoParticipacaoProjetoRepository.class);
        VinculoParticipanteProducaoRepository vPartProd = mock(VinculoParticipanteProducaoRepository.class);

        ParticipanteService service = new ParticipanteService(partRepo, projRepo, vPartProj, vPartProd);

        when(partRepo.existeAtivo("11144477735")).thenReturn(true);
        when(projRepo.contarAtivosPorCoordenador("11144477735")).thenReturn(0);
        when(partRepo.deletar("11144477735")).thenReturn(1);

        assertTrue(service.deletar("11144477735"));
        verify(vPartProj).desativarPorParticipante("11144477735");
        verify(vPartProd).desativarPorParticipante("11144477735");
        verify(partRepo).deletar("11144477735");
    }

    @Test
    void excluirProjetoPropagaCascataLogica() {
        ProjetoRepository projRepo = mock(ProjetoRepository.class);
        ProducaoCientificaRepository prodRepo = mock(ProducaoCientificaRepository.class);
        VinculoParticipacaoProjetoRepository vPartProj = mock(VinculoParticipacaoProjetoRepository.class);
        VinculoFinanciamentoProjetoRepository vFinProj = mock(VinculoFinanciamentoProjetoRepository.class);
        VinculoParticipanteProducaoRepository vPartProd = mock(VinculoParticipanteProducaoRepository.class);

        ProjetoService service = new ProjetoService(projRepo, prodRepo, vPartProj, vFinProj, vPartProd);

        when(projRepo.deletar("PRJ-01")).thenReturn(1);

        assertTrue(service.deletar("PRJ-01"));

        InOrder order = inOrder(projRepo, vPartProd, prodRepo, vPartProj, vFinProj);
        order.verify(projRepo).deletar("PRJ-01");
        order.verify(vPartProd).desativarPorProjeto("PRJ-01");
        order.verify(prodRepo).desativarPorProjeto("PRJ-01");
        order.verify(vPartProj).desativarPorProjeto("PRJ-01");
        order.verify(vFinProj).desativarPorProjeto("PRJ-01");
    }

    @Test
    void excluirFinanciamentoEProducaoPropagaCascata() {
        FinanciamentoRepository finRepo = mock(FinanciamentoRepository.class);
        VinculoFinanciamentoProjetoRepository vFinProj = mock(VinculoFinanciamentoProjetoRepository.class);
        FinanciamentoService finService = new FinanciamentoService(finRepo, vFinProj);

        when(finRepo.deletar(4)).thenReturn(1);
        assertTrue(finService.deletar(4));
        verify(vFinProj).desativarPorFinanciamento(4);

        ProducaoCientificaRepository prodRepo = mock(ProducaoCientificaRepository.class);
        VinculoParticipanteProducaoRepository vPartProd = mock(VinculoParticipanteProducaoRepository.class);
        ProducaoCientificaService prodService = new ProducaoCientificaService(prodRepo, vPartProd);

        when(prodRepo.deletar(9)).thenReturn(1);
        assertTrue(prodService.deletar(9));
        verify(vPartProd).desativarPorProducao(9);
    }
}
