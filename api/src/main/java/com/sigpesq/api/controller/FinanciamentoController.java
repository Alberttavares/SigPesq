package com.sigpesq.api.controller;

import com.sigpesq.api.dto.FinanciamentoRequest;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.sigpesq.api.model.Financiamento;
import com.sigpesq.api.service.FinanciamentoService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/financiamentos")
@CrossOrigin(origins = "http://localhost:3000")
public class FinanciamentoController {

    private final FinanciamentoService service;

    public FinanciamentoController(FinanciamentoService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<List<Financiamento>> listar() {
        return ResponseEntity.ok(service.listarTodos());
    }

    @GetMapping("/{id}")
    public ResponseEntity<Financiamento> buscar(@PathVariable int id) {
        Financiamento f = service.buscarPorId(id);
        if (f == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(f);
    }

    @PostMapping
    public ResponseEntity<?> criar(@Valid @RequestBody FinanciamentoRequest request) {
        try {
            service.salvar(request.toModel());
            return ResponseEntity.status(HttpStatus.CREATED).body("Financiamento cadastrado com sucesso.");
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("Erro ao cadastrar financiamento: " + e.getMessage());
        }
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> atualizar(@PathVariable int id, @Valid @RequestBody FinanciamentoRequest request) {
        try {
            int linhasAfetadas = service.atualizar(id, request.toModel());
            if (linhasAfetadas == 0) {
                return ResponseEntity.notFound().build();
            }
            return ResponseEntity.ok("Financiamento atualizado com sucesso.");
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("Erro ao atualizar financiamento: " + e.getMessage());
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> deletar(@PathVariable int id) {
        if (!service.deletar(id)) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.noContent().build();
    }
}
