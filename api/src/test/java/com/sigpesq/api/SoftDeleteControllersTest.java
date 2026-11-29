package com.sigpesq.api;

import com.sigpesq.api.controller.*;
import com.sigpesq.api.exception.ConflitoExclusaoException;
import com.sigpesq.api.exception.GlobalExceptionHandler;
import com.sigpesq.api.model.Participante;
import com.sigpesq.api.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class SoftDeleteControllersTest {

    @Test
    void authLoginRejeitaParticipanteExcluido() throws Exception {
        ParticipanteService service = mock(ParticipanteService.class);
        when(service.autenticar("11144477735", "adminadmin")).thenReturn(null);

        MockMvc mvc = MockMvcBuilders.standaloneSetup(new AuthController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cpf\":\"11144477735\",\"senha\":\"adminadmin\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void participanteDeleteRetorna204Ou404Ou409() throws Exception {
        ParticipanteService service = mock(ParticipanteService.class);
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new ParticipanteController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        when(service.deletar("11144477735")).thenReturn(true);
        mvc.perform(delete("/api/participantes/11144477735"))
                .andExpect(status().isNoContent());

        when(service.deletar("99999999999")).thenReturn(false);
        mvc.perform(delete("/api/participantes/99999999999"))
                .andExpect(status().isNotFound());

        when(service.deletar("11144477735")).thenThrow(new ConflitoExclusaoException("Coordena projeto ativo"));
        mvc.perform(delete("/api/participantes/11144477735"))
                .andExpect(status().isConflict())
                .andExpect(content().string("Coordena projeto ativo"));
    }

    @Test
    void participanteCriarAdminBloqueiaSolicitanteInativo() throws Exception {
        ParticipanteService service = mock(ParticipanteService.class);
        when(service.isAdministrador("11144477735")).thenReturn(false);

        MockMvc mvc = MockMvcBuilders.standaloneSetup(new ParticipanteController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        mvc.perform(post("/api/participantes")
                        .header("X-Solicitante-Cpf", "11144477735")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cpf\":\"52998224725\",\"nome\":\"Admin Novo\",\"emailInstitucional\":\"novo@ufes.br\",\"tipo\":\"D\",\"senha\":\"123456\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void participanteConflitoAtivoRetorna409() throws Exception {
        ParticipanteService service = mock(ParticipanteService.class);
        doThrow(new DuplicateKeyException("Ativo")).when(service).salvar(any(Participante.class));

        MockMvc mvc = MockMvcBuilders.standaloneSetup(new ParticipanteController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        mvc.perform(post("/api/participantes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cpf\":\"52998224725\",\"nome\":\"Docente Teste\",\"emailInstitucional\":\"docente@ufes.br\",\"tipo\":\"P\",\"senha\":\"123456\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void projetoFinanciamentoProducaoDeleteRetornam204Ou404() throws Exception {
        ProjetoService projService = mock(ProjetoService.class);
        when(projService.deletar("PRJ-01")).thenReturn(true);
        when(projService.deletar("PRJ-99")).thenReturn(false);

        MockMvc projMvc = MockMvcBuilders.standaloneSetup(new ProjetoController(projService)).build();
        projMvc.perform(delete("/api/projetos/PRJ-01")).andExpect(status().isNoContent());
        projMvc.perform(delete("/api/projetos/PRJ-99")).andExpect(status().isNotFound());

        FinanciamentoService finService = mock(FinanciamentoService.class);
        when(finService.deletar(1)).thenReturn(true);
        when(finService.deletar(99)).thenReturn(false);

        MockMvc finMvc = MockMvcBuilders.standaloneSetup(new FinanciamentoController(finService)).build();
        finMvc.perform(delete("/api/financiamentos/1")).andExpect(status().isNoContent());
        finMvc.perform(delete("/api/financiamentos/99")).andExpect(status().isNotFound());

        ProducaoCientificaService prodService = mock(ProducaoCientificaService.class);
        when(prodService.deletar(1)).thenReturn(true);
        when(prodService.deletar(99)).thenReturn(false);

        MockMvc prodMvc = MockMvcBuilders.standaloneSetup(new ProducaoCientificaController(prodService)).build();
        prodMvc.perform(delete("/api/producoes/1")).andExpect(status().isNoContent());
        prodMvc.perform(delete("/api/producoes/99")).andExpect(status().isNotFound());
    }
}
