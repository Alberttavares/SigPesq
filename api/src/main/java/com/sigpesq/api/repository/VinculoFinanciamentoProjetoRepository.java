package com.sigpesq.api.repository;

import com.sigpesq.api.model.VinculoFinanciamentoProjeto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Repository
public class VinculoFinanciamentoProjetoRepository {

    private final JdbcTemplate jdbc;

    public VinculoFinanciamentoProjetoRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private final RowMapper<VinculoFinanciamentoProjeto> rowMapper = (rs, rowNum) -> {
        VinculoFinanciamentoProjeto v = new VinculoFinanciamentoProjeto();
        v.setIdVinculoFinanciamento(rs.getInt("id_vinculo_financiamento"));
        v.setIdFinanciamento(rs.getInt("id_financiamento"));
        v.setAgenciaFinanciadora(rs.getString("agencia_financiadora"));
        v.setTipoFomento(rs.getString("tipo_fomento"));
        v.setCodigoProjeto(rs.getString("codigo_projeto"));
        v.setTituloProjeto(rs.getString("titulo_projeto"));
        v.setTipoApoio(rs.getString("tipo_apoio"));
        v.setValorApoio(rs.getObject("valor_apoio", Double.class));
        return v;
    };

    private void validarFinanciamentoEProjetoAtivos(int idFinanciamento, String codigoProjeto) {
        Integer totalFinanciamento = jdbc.queryForObject(
                "SELECT COUNT(*) FROM financiamento WHERE id_financiamento = ? AND ativo = 'S'",
                Integer.class,
                idFinanciamento
        );
        if (totalFinanciamento == null || totalFinanciamento == 0) {
            throw new IllegalArgumentException("Financiamento não encontrado ou inativo.");
        }

        Integer totalProjeto = jdbc.queryForObject(
                "SELECT COUNT(*) FROM projeto WHERE codigo = ? AND ativo = 'S'",
                Integer.class,
                codigoProjeto
        );
        if (totalProjeto == null || totalProjeto == 0) {
            throw new IllegalArgumentException("Projeto não encontrado ou inativo.");
        }
    }

    private void validarSaldoDisponivel(int idFinanciamento, Integer idVinculoIgnorar, Double novoValor) {
        if (novoValor == null) {
            return; // Coluna valor_apoio aceita NULL no banco
        }
        if (novoValor <= 0) {
            throw new IllegalArgumentException("O valor de apoio deve ser maior que zero.");
        }

        List<Double> totais = jdbc.query(
                "SELECT valor_total FROM financiamento WHERE id_financiamento = ? AND ativo = 'S'",
                (rs, rowNum) -> rs.getObject("valor_total", Double.class),
                idFinanciamento
        );

        if (totais.isEmpty() || totais.get(0) == null) {
            throw new IllegalArgumentException("Financiamento não encontrado.");
        }

        double valorTotal = totais.get(0);
        Double jaAlocadoObj = jdbc.queryForObject(
                "SELECT COALESCE(SUM(valor_apoio), 0) FROM vinculo_financiamento_projeto " +
                "WHERE id_financiamento = ? AND id_vinculo_financiamento <> ? AND ativo = 'S'",
                Double.class,
                idFinanciamento,
                idVinculoIgnorar != null ? idVinculoIgnorar : -1
        );
        double jaAlocado = jaAlocadoObj != null ? jaAlocadoObj : 0.0;

        if (jaAlocado + novoValor > valorTotal) {
            throw new IllegalArgumentException("O valor de apoio excede o saldo disponível do financiamento (Total: R$ " + valorTotal + ").");
        }
    }

    @Transactional
    public void salvar(VinculoFinanciamentoProjeto v) {
        validarFinanciamentoEProjetoAtivos(v.getIdFinanciamento(), v.getCodigoProjeto());

        Integer proximoId = jdbc.queryForObject(
                "SELECT COALESCE(MAX(id_vinculo_financiamento), 0) + 1 FROM vinculo_financiamento_projeto",
                Integer.class
        );

        String sql = "INSERT INTO vinculo_financiamento_projeto (id_vinculo_financiamento, id_financiamento, codigo_projeto, tipo_apoio, valor_apoio, ativo) " +
                     "VALUES (?, ?, ?, ?, ?, 'S')";

        jdbc.update(sql,
                proximoId,
                v.getIdFinanciamento(),
                v.getCodigoProjeto(),
                v.getTipoApoio(),
                v.getValorApoio()
        );

        v.setIdVinculoFinanciamento(proximoId);
    }

    public List<VinculoFinanciamentoProjeto> listarTodos() {
        String sql = "SELECT v.*, f.agencia_financiadora, f.tipo_fomento, p.titulo AS titulo_projeto " +
                     "FROM vinculo_financiamento_projeto v " +
                     "INNER JOIN financiamento f ON v.id_financiamento = f.id_financiamento " +
                     "INNER JOIN projeto p ON v.codigo_projeto = p.codigo " +
                     "WHERE v.ativo = 'S' AND f.ativo = 'S' AND p.ativo = 'S' " +
                     "ORDER BY v.id_vinculo_financiamento DESC";
        return jdbc.query(sql, rowMapper);
    }

    public List<VinculoFinanciamentoProjeto> buscarPorProjeto(String codigoProjeto) {
        String sql = "SELECT v.*, f.agencia_financiadora, f.tipo_fomento, p.titulo AS titulo_projeto " +
                     "FROM vinculo_financiamento_projeto v " +
                     "INNER JOIN financiamento f ON v.id_financiamento = f.id_financiamento " +
                     "INNER JOIN projeto p ON v.codigo_projeto = p.codigo " +
                     "WHERE v.codigo_projeto = ? AND v.ativo = 'S' AND f.ativo = 'S' AND p.ativo = 'S' " +
                     "ORDER BY v.id_vinculo_financiamento DESC";
        return jdbc.query(sql, rowMapper, codigoProjeto);
    }

    public int atualizar(int idVinculo, VinculoFinanciamentoProjeto v) {
        List<Integer> idsFinanciamento = jdbc.query(
                "SELECT id_financiamento FROM vinculo_financiamento_projeto WHERE id_vinculo_financiamento = ? AND ativo = 'S'",
                (rs, rowNum) -> rs.getInt("id_financiamento"),
                idVinculo
        );
        if (idsFinanciamento.isEmpty()) {
            return 0;
        }

        validarSaldoDisponivel(idsFinanciamento.get(0), idVinculo, v.getValorApoio());

        String sql = "UPDATE vinculo_financiamento_projeto SET tipo_apoio = ?, valor_apoio = ? " +
                     "WHERE id_vinculo_financiamento = ? AND ativo = 'S'";
        return jdbc.update(sql, v.getTipoApoio(), v.getValorApoio(), idVinculo);
    }

    public int deletar(int idVinculo) {
        String sql = "UPDATE vinculo_financiamento_projeto SET ativo = 'N' WHERE id_vinculo_financiamento = ? AND ativo = 'S'";
        return jdbc.update(sql, idVinculo);
    }

    public int desativarPorProjeto(String codigoProjeto) {
        String sql = "UPDATE vinculo_financiamento_projeto SET ativo = 'N' WHERE codigo_projeto = ? AND ativo = 'S'";
        return jdbc.update(sql, codigoProjeto);
    }

    public int desativarPorFinanciamento(int idFinanciamento) {
        String sql = "UPDATE vinculo_financiamento_projeto SET ativo = 'N' WHERE id_financiamento = ? AND ativo = 'S'";
        return jdbc.update(sql, idFinanciamento);
    }
}
