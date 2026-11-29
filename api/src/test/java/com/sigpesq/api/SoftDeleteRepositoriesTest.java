package com.sigpesq.api;

import com.sigpesq.api.model.*;
import com.sigpesq.api.repository.*;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class SoftDeleteRepositoriesTest {

    @Test
    @SuppressWarnings("unchecked")
    void participanteAuthAndAdminFilterActiveOnly() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        ParticipanteRepository repo = new ParticipanteRepository(jdbc);

        when(jdbc.queryForObject(anyString(), eq(Integer.class), any())).thenReturn(0);
        assertFalse(repo.isAdministrador("111.444.777-35"));

        ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);
        verify(jdbc).queryForObject(sqlCaptor.capture(), eq(Integer.class), eq("11144477735"));
        assertTrue(sqlCaptor.getValue().contains("ativo = 'S'"));
        assertTrue(sqlCaptor.getValue().contains("tipo = 'D'"));

        when(jdbc.query(anyString(), any(RowMapper.class), any())).thenReturn(List.of());
        assertNull(repo.autenticar("11144477735", "adminadmin"));
        verify(jdbc).query(sqlCaptor.capture(), any(RowMapper.class), eq("11144477735"));
        assertTrue(sqlCaptor.getValue().contains("ativo = 'S'"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void participanteSalvarReativacaoEConflito() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        ParticipanteRepository repo = new ParticipanteRepository(jdbc);

        Participante p = new Participante();
        p.setCpf("11144477735");
        p.setNome("Teste");
        p.setEmailInstitucional("teste@ufes.br");
        p.setTipo("P");
        p.setSenha("123456");

        // Caso 1: já existe ativo -> DuplicateKeyException
        when(jdbc.query(eq("SELECT ativo FROM participante WHERE cpf = ?"), any(RowMapper.class), eq("11144477735")))
                .thenReturn(List.of("S"));
        assertThrows(DuplicateKeyException.class, () -> repo.salvar(p));

        // Caso 2: existe inativo -> UPDATE reativando ativo = 'S'
        when(jdbc.query(eq("SELECT ativo FROM participante WHERE cpf = ?"), any(RowMapper.class), eq("11144477735")))
                .thenReturn(List.of("N"));
        repo.salvar(p);
        verify(jdbc).update(
                argThat((String sql) -> sql.contains("UPDATE participante SET") && sql.contains("ativo = 'S'") && sql.contains("ativo = 'N'")),
                eq("Teste"), eq("teste@ufes.br"), eq("P"), anyString(), eq("11144477735")
        );
    }

    @Test
    @SuppressWarnings("unchecked")
    void projetoSalvarReativacaoEDeleteLogico() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        ProjetoRepository repo = new ProjetoRepository(jdbc);

        Projeto pr = new Projeto();
        pr.setCodigo("PRJ-01");
        pr.setTitulo("Projeto 1");
        pr.setSituacao("E");
        pr.setCpfCoordenador("11144477735");
        pr.setDataInicio(LocalDate.of(2026, 1, 1));

        when(jdbc.query(contains("FROM participante WHERE cpf = ? AND ativo = 'S'"), any(RowMapper.class), eq("11144477735")))
                .thenReturn(List.of("P"));
        when(jdbc.query(eq("SELECT ativo FROM projeto WHERE codigo = ?"), any(RowMapper.class), eq("PRJ-01")))
                .thenReturn(List.of("N"));

        repo.salvar(pr);
        verify(jdbc).update(
                argThat((String sql) -> sql.contains("UPDATE projeto SET") && sql.contains("ativo = 'S'") && sql.contains("ativo = 'N'")),
                any(), any(), any(), any(), any(), eq("11144477735"), eq("PRJ-01")
        );

        when(jdbc.update(anyString(), eq("PRJ-01"))).thenReturn(1);
        assertEquals(1, repo.deletar("PRJ-01"));
        verify(jdbc).update("UPDATE projeto SET ativo = 'N' WHERE codigo = ? AND ativo = 'S'", "PRJ-01");
    }

    @Test
    void financiamentoEProducaoMaxIdSemFiltroAtivo() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        FinanciamentoRepository finRepo = new FinanciamentoRepository(jdbc);
        when(jdbc.queryForObject("SELECT COALESCE(MAX(id_financiamento), 0) + 1 FROM financiamento", Integer.class))
                .thenReturn(10);

        Financiamento f = new Financiamento();
        f.setAgenciaFinanciadora("CNPq");
        f.setTipoFomento("Bolsa");
        f.setValorTotal(new BigDecimal("1000.00"));
        finRepo.salvar(f);
        assertEquals(10, f.getIdFinanciamento());
        verify(jdbc).queryForObject("SELECT COALESCE(MAX(id_financiamento), 0) + 1 FROM financiamento", Integer.class);

        ProducaoCientificaRepository prodRepo = new ProducaoCientificaRepository(jdbc);
        when(jdbc.queryForObject("SELECT COUNT(*) FROM projeto WHERE codigo = ? AND ativo = 'S'", Integer.class, "PRJ-01"))
                .thenReturn(1);
        when(jdbc.queryForObject("SELECT COALESCE(MAX(id_producao), 0) + 1 FROM producao_cientifica", Integer.class))
                .thenReturn(5);

        ProducaoCientifica pc = new ProducaoCientifica();
        pc.setCodigoProjeto("PRJ-01");
        pc.setTitulo("Artigo");
        pc.setTipo("Artigo");
        prodRepo.salvar(pc);
        assertEquals(5, pc.getIdProducao());
        verify(jdbc).queryForObject("SELECT COALESCE(MAX(id_producao), 0) + 1 FROM producao_cientifica", Integer.class);
    }

    @Test
    @SuppressWarnings("unchecked")
    void vinculosJoinsFiltradosEDeleteLogico() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);

        VinculoParticipacaoProjetoRepository vPartProj = new VinculoParticipacaoProjetoRepository(jdbc);
        vPartProj.listarTodos();
        verify(jdbc).query(
                argThat((String sql) -> sql.contains("v.ativo = 'S'") && sql.contains("pa.ativo = 'S'") && sql.contains("pr.ativo = 'S'")),
                any(RowMapper.class)
        );
        vPartProj.deletar("PRJ-01", "11144477735");
        verify(jdbc).update("UPDATE vinculo_participacao_projeto SET ativo = 'N' WHERE codigo_projeto = ? AND cpf_participante = ? AND ativo = 'S'",
                "PRJ-01", "11144477735");

        VinculoFinanciamentoProjetoRepository vFinProj = new VinculoFinanciamentoProjetoRepository(jdbc);
        vFinProj.listarTodos();
        verify(jdbc).query(
                argThat((String sql) -> sql.contains("v.ativo = 'S'") && sql.contains("f.ativo = 'S'") && sql.contains("p.ativo = 'S'")),
                any(RowMapper.class)
        );
        vFinProj.deletar(7);
        verify(jdbc).update("UPDATE vinculo_financiamento_projeto SET ativo = 'N' WHERE id_vinculo_financiamento = ? AND ativo = 'S'", 7);

        VinculoParticipanteProducaoRepository vPartProd = new VinculoParticipanteProducaoRepository(jdbc);
        vPartProd.listarTodos();
        verify(jdbc).query(
                argThat((String sql) -> sql.contains("v.ativo = 'S'") && sql.contains("pa.ativo = 'S'") && sql.contains("pc.ativo = 'S'")),
                any(RowMapper.class)
        );
        vPartProd.deletar("11144477735", 3);
        verify(jdbc).update("UPDATE vinculo_participante_producao SET ativo = 'N' WHERE cpf_participante = ? AND id_producao = ? AND ativo = 'S'",
                "11144477735", 3);
    }
}
