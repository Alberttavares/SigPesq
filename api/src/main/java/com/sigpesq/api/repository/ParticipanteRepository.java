package com.sigpesq.api.repository;

import com.sigpesq.api.model.Participante;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class ParticipanteRepository {

    private final JdbcTemplate jdbc;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public ParticipanteRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private String limparCpf(String cpf) {
        return cpf == null ? null : cpf.replaceAll("\\D", "");
    }

    // Mapeia cada linha retornada do MySQL para o objeto Java (sem expor a senha)
    private final RowMapper<Participante> rowMapper = (rs, rowNum) -> {
        Participante p = new Participante();
        p.setCpf(rs.getString("cpf"));
        p.setNome(rs.getString("nome"));
        p.setEmailInstitucional(rs.getString("email_institucional"));
        p.setTipo(rs.getString("tipo"));
        return p;
    };

    // Verifica se o participante ativo é administrador
    public boolean isAdministrador(String cpf) {
        String cpfLimpo = limparCpf(cpf);
        if (cpfLimpo == null || cpfLimpo.isBlank()) {
            return false;
        }
        String sql = "SELECT COUNT(*) FROM participante WHERE cpf = ? AND tipo = 'D' AND ativo = 'S'";
        Integer total = jdbc.queryForObject(sql, Integer.class, cpfLimpo);
        return total != null && total > 0;
    }

    public boolean existeAtivo(String cpf) {
        String cpfLimpo = limparCpf(cpf);
        if (cpfLimpo == null || cpfLimpo.isBlank()) {
            return false;
        }
        String sql = "SELECT COUNT(*) FROM participante WHERE cpf = ? AND ativo = 'S'";
        Integer total = jdbc.queryForObject(sql, Integer.class, cpfLimpo);
        return total != null && total > 0;
    }

    // AUTH (Valida CPF ativo e compara a senha pura com o hash BCrypt do banco)
    public Participante autenticar(String cpf, String senhaPura) {
        String cpfLimpo = limparCpf(cpf);
        String sql = "SELECT cpf, nome, email_institucional, tipo, senha FROM participante WHERE cpf = ? AND ativo = 'S'";

        List<Participante> lista = jdbc.query(sql, (rs, rowNum) -> {
            Participante p = new Participante();
            p.setCpf(rs.getString("cpf"));
            p.setNome(rs.getString("nome"));
            p.setEmailInstitucional(rs.getString("email_institucional"));
            p.setTipo(rs.getString("tipo"));
            p.setSenha(rs.getString("senha"));
            return p;
        }, cpfLimpo);

        if (lista.isEmpty()) {
            return null;
        }

        Participante participante = lista.get(0);
        if (!passwordEncoder.matches(senhaPura, participante.getSenha())) {
            return null;
        }

        return participante;
    }

    // CREATE (ou reativação de registro logicamente excluído)
    public void salvar(Participante p) {
        String cpfLimpo = limparCpf(p.getCpf());
        String senhaHash = passwordEncoder.encode(p.getSenha());

        List<String> statusExistente = jdbc.query(
                "SELECT ativo FROM participante WHERE cpf = ?",
                (rs, rowNum) -> rs.getString("ativo"),
                cpfLimpo
        );

        if (!statusExistente.isEmpty()) {
            if ("S".equals(statusExistente.get(0))) {
                throw new DuplicateKeyException("Já existe um participante ativo cadastrado com este CPF.");
            }
            String reativarSql = "UPDATE participante SET nome = ?, email_institucional = ?, tipo = ?, senha = ?, ativo = 'S' " +
                                 "WHERE cpf = ? AND ativo = 'N'";
            jdbc.update(reativarSql, p.getNome(), p.getEmailInstitucional(), p.getTipo(), senhaHash, cpfLimpo);
            return;
        }

        String sql = "INSERT INTO participante (cpf, nome, email_institucional, tipo, senha, ativo) VALUES (?, ?, ?, ?, ?, 'S')";
        jdbc.update(sql, cpfLimpo, p.getNome(), p.getEmailInstitucional(), p.getTipo(), senhaHash);
    }

    // READ (Todos os ativos)
    public List<Participante> listarTodos() {
        String sql = "SELECT cpf, nome, email_institucional, tipo FROM participante WHERE ativo = 'S' ORDER BY nome";
        return jdbc.query(sql, rowMapper);
    }

    // READ (Por CPF ativo)
    public Participante buscarPorCpf(String cpf) {
        String sql = "SELECT cpf, nome, email_institucional, tipo FROM participante WHERE cpf = ? AND ativo = 'S'";
        List<Participante> lista = jdbc.query(sql, rowMapper, limparCpf(cpf));
        return lista.isEmpty() ? null : lista.get(0);
    }

    // UPDATE (atualiza a senha apenas se uma nova for enviada, somente se ativo)
    public int atualizar(String cpf, Participante p) {
        String cpfLimpo = limparCpf(cpf);
        if (p.getSenha() != null && !p.getSenha().isBlank()) {
            String sql = "UPDATE participante SET nome = ?, email_institucional = ?, tipo = ?, senha = ? WHERE cpf = ? AND ativo = 'S'";
            String senhaHash = passwordEncoder.encode(p.getSenha());
            return jdbc.update(sql, p.getNome(), p.getEmailInstitucional(), p.getTipo(), senhaHash, cpfLimpo);
        }

        String sql = "UPDATE participante SET nome = ?, email_institucional = ?, tipo = ? WHERE cpf = ? AND ativo = 'S'";
        return jdbc.update(sql, p.getNome(), p.getEmailInstitucional(), p.getTipo(), cpfLimpo);
    }

    // DELETE (exclusão lógica)
    public int deletar(String cpf) {
        String sql = "UPDATE participante SET ativo = 'N' WHERE cpf = ? AND ativo = 'S'";
        return jdbc.update(sql, limparCpf(cpf));
    }
}
