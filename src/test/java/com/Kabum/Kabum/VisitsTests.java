package com.Kabum.Kabum;

import com.Kabum.Kabum.Controller.ProductVisitController;
import com.Kabum.Kabum.Repository.ProductVisitRepository;
import com.Kabum.Kabum.Service.ProductVisitService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** No Spring context or database: standalone MVC, real service, mocked repository. */
class VisitsTests {
    private ProductVisitRepository repository;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        repository = mock(ProductVisitRepository.class);
        ProductVisitService service = new ProductVisitService(repository);
        ProductVisitController controller = new ProductVisitController(service);
        mvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void registersOneIncrementWithoutReadingTotal() throws Exception {
        when(repository.incrementVisits(7)).thenReturn(1);
        mvc.perform(post("/api/products/7/visits"))
            .andExpect(status().isNoContent()).andExpect(content().string(""));
        verify(repository).incrementVisits(7);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void clientTotalsCannotReplaceCounter() throws Exception {
        when(repository.incrementVisits(7)).thenReturn(1);
        for (String total : new String[]{"0", "-1", "999999", "null"}) {
            mvc.perform(post("/api/products/7/visits")
                .contentType("application/json").content("{\"visits\":" + total + "}"))
                .andExpect(status().isNoContent());
        }
        verify(repository, times(4)).incrementVisits(7);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void missingProductReturns404() throws Exception {
        mvc.perform(post("/api/products/999/visits")).andExpect(status().isNotFound());
        verify(repository).incrementVisits(999);
    }

    @Test
    void oldPutAndInvalidIdCannotWrite() throws Exception {
        mvc.perform(put("/api/products/7/visits")
            .contentType("application/json").content("{\"visits\":0}"))
            .andExpect(status().isMethodNotAllowed());
        mvc.perform(post("/api/products/not-an-id/visits")).andExpect(status().isBadRequest());
        verifyNoInteractions(repository);
    }
}
