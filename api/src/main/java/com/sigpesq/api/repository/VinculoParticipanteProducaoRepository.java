package com.sigpesq.api.repository;

import com.sigpesq.api.model.VinculoParticipanteProducao;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class VinculoParticipanteProducaoRepository {

    private final JdbcTemplate jdbc;

    public VinculoParticipanteProducaoRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private String limparCpf(String cpf) {
        return cpf == null ? null : cpf.replaceAll("\\D", "");
    }

    private final RowMapper<VinculoParticipanteProducao> rowMapper = (rs, rowNum) -> {
        VinculoParticipanteProducao v = new VinculoParticipanteProducao();
        v.setIdProducao(rs.getInt("id_producao"));
        v.setTituloProducao(rs.getString("titulo_producao"));
        v.setCpfParticipante(rs.getString("cpf_participante"));
        v.setNomeParticipante(rs.getString("nome_participante"));
        v.setTipoParticipante(rs.getString("tipo_participante"));
        v.setTipoParticipacao(rs.getString("tipo_participacao"));
        v.setDataInicio(rs.getDate("data_inicio") != null ? rs.getDate("data_inicio").toLocalDate() : null);
        v.setDataTermino(rs.getDate("data_termino") != null ? rs.getDate("data_termino").toLocalDate() : null);
        return v;
    };

    private void validarParticipanteEProducaoAtivos(String cpfParticipante, int idProducao) {
        Integer totalParticipante = jdbc.queryForObject(
                "SELECT COUNT(*) FROM participante WHERE cpf = ? AND ativo = 'S'",
                Integer.class,
                cpfParticipante
        );
        if (totalParticipante == null || totalParticipante == 0) {
            throw new IllegalArgumentException("Participante não encontrado ou inativo.");
        }

        Integer totalProducao = jdbc.queryForObject(
                "SELECT COUNT(*) FROM producao_cientifica WHERE id_producao = ? AND ativo = 'S'",
                Integer.class,
                idProducao
        );
        if (totalProducao == null || totalProducao == 0) {
            throw new IllegalArgumentException("Produção científica não encontrada ou inativa.");
        }
    }

    public void salvar(VinculoParticipanteProducao v) {
        String cpfLimpo = limparCpf(v.getCpfParticipante());
        validarParticipanteEProducaoAtivos(cpfLimpo, v.getIdProducao());

        List<String> statusExistente = jdbc.query(
                "SELECT ativo FROM vinculo_participante_producao WHERE cpf_participante = ? AND id_producao = ?",
                (rs, rowNum) -> rs.getString("ativo"),
                cpfLimpo,
                v.getIdProducao()
        );

        if (!statusExistente.isEmpty()) {
            if ("S".equals(statusExistente.get(0))) {
                throw new DuplicateKeyException("Erro: Este participante já está cadastrado como autor desta produção.");
            }
            String reativarSql = "UPDATE vinculo_participante_producao " +
                                 "SET tipo_participacao = ?, data_inicio = ?, data_termino = ?, ativo = 'S' " +
                                 "WHERE cpf_participante = ? AND id_producao = ? AND ativo = 'N'";
            jdbc.update(reativarSql,
                    v.getTipoParticipacao(),
                    v.getDataInicio(),
                    v.getDataTermino(),
                    cpfLimpo,
                    v.getIdProducao());
            return;
        }

        String sql = "INSERT INTO vinculo_participante_producao " +
                     "(id_producao, cpf_participante, tipo_participacao, data_inicio, data_termino, ativo) " +
                     "VALUES (?, ?, ?, ?, ?, 'S')";
        jdbc.update(sql,
                v.getIdProducao(),
                cpfLimpo,
                v.getTipoParticipacao(),
                v.getDataInicio(),
                v.getDataTermino());
    }

    public List<VinculoParticipanteProducao> listarTodos() {
        String sql = "SELECT v.*, pa.nome AS nome_participante, pa.tipo AS tipo_participante, pc.titulo AS titulo_producao " +
                     "FROM vinculo_participante_producao v " +
                     "INNER JOIN participante pa ON v.cpf_participante = pa.cpf " +
                     "INNER JOIN producao_cientifica pc ON v.id_producao = pc.id_producao " +
                     "WHERE v.ativo = 'S' AND pa.ativo = 'S' AND pc.ativo = 'S' " +
                     "ORDER BY v.id_producao DESC";
        return jdbc.query(sql, rowMapper);
    }

    public List<VinculoParticipanteProducao> buscarPorProducao(int idProducao) {
        String sql = "SELECT v.*, pa.nome AS nome_participante, pa.tipo AS tipo_participante, pc.titulo AS titulo_producao " +
                     "FROM vinculo_participante_producao v " +
                     "INNER JOIN participante pa ON v.cpf_participante = pa.cpf " +
                     "INNER JOIN producao_cientifica pc ON v.id_producao = pc.id_producao " +
                     "WHERE v.id_producao = ? AND v.ativo = 'S' AND pa.ativo = 'S' AND pc.ativo = 'S'";
        return jdbc.query(sql, rowMapper, idProducao);
    }

    public List<VinculoParticipanteProducao> buscarPorParticipante(String cpfParticipante) {
        String sql = "SELECT v.*, pa.nome AS nome_participante, pa.tipo AS tipo_participante, pc.titulo AS titulo_producao " +
                     "FROM vinculo_participante_producao v " +
                     "INNER JOIN participante pa ON v.cpf_participante = pa.cpf " +
                     "INNER JOIN producao_cientifica pc ON v.id_producao = pc.id_producao " +
                     "WHERE v.cpf_participante = ? AND v.ativo = 'S' AND pa.ativo = 'S' AND pc.ativo = 'S'";
        return jdbc.query(sql, rowMapper, limparCpf(cpfParticipante));
    }

    public int atualizar(String cpfParticipante, int idProducao, VinculoParticipanteProducao v) {
        String sql = "UPDATE vinculo_participante_producao " +
                     "SET tipo_participacao = ?, data_inicio = ?, data_termino = ? " +
                     "WHERE cpf_participante = ? AND id_producao = ? AND ativo = 'S'";
        return jdbc.update(sql,
                v.getTipoParticipacao(),
                v.getDataInicio(),
                v.getDataTermino(),
                limparCpf(cpfParticipante),
                idProducao);
    }

    public int deletar(String cpfParticipante, int idProducao) {
        String sql = "UPDATE vinculo_participante_producao SET ativo = 'N' WHERE cpf_participante = ? AND id_producao = ? AND ativo = 'S'";
        return jdbc.update(sql, limparCpf(cpfParticipante), idProducao);
    }

    public int desativarPorParticipante(String cpfParticipante) {
        String sql = "UPDATE vinculo_participante_producao SET ativo = 'N' WHERE cpf_participante = ? AND ativo = 'S'";
        return jdbc.update(sql, limparCpf(cpfParticipante));
    }

    public int desativarPorProducao(int idProducao) {
        String sql = "UPDATE vinculo_participante_producao SET ativo = 'N' WHERE id_producao = ? AND ativo = 'S'";
        return jdbc.update(sql, idProducao);
    }

    public int desativarPorProjeto(String codigoProjeto) {
        String sql = "UPDATE vinculo_participante_producao SET ativo = 'N' " +
                     "WHERE ativo = 'S' AND id_producao IN (" +
                     "SELECT id_producao FROM producao_cientifica WHERE codigo_projeto = ? AND ativo = 'S'" +
                     ")";
        return jdbc.update(sql, codigoProjeto);
    }
}
