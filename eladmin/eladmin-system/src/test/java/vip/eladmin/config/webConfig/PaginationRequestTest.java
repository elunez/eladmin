package vip.eladmin.config.webConfig;

import vip.eladmin.exception.handler.GlobalExceptionHandler;
import vip.eladmin.modules.system.rest.DictDetailController;
import vip.eladmin.modules.system.service.DictDetailService;
import vip.eladmin.modules.system.service.dto.DictDetailQueryCriteria;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.data.web.SortHandlerMethodArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PaginationRequestTest {

    private final DictDetailService service = mock(DictDetailService.class);
    private MockMvc mvc;

    @BeforeEach
    void configureMvc() {
        SortHandlerMethodArgumentResolver resolver = new SortHandlerMethodArgumentResolver();
        mvc = MockMvcBuilders.standaloneSetup(new DictDetailController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver(resolver))
                .addInterceptors(new SortParameterInterceptor("sort", () -> resolver))
                .build();
    }

    @Test
    void passesBothFrontendPagesWithTheirSortToTheQuery() throws Exception {
        Sort sort = Sort.by(Sort.Order.asc("dictSort"), Sort.Order.desc("id"));
        mvc.perform(get("/api/dictDetail").param("page", "0").param("size", "2")
                        .param("sort", "dictSort,asc", "id,desc"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/dictDetail").param("page", "1").param("size", "2")
                        .param("sort", "dictSort,asc", "id,desc"))
                .andExpect(status().isOk());

        verify(service).queryAll(any(DictDetailQueryCriteria.class), eq(PageRequest.of(0, 2, sort)));
        verify(service).queryAll(any(DictDetailQueryCriteria.class), eq(PageRequest.of(1, 2, sort)));
    }

    @Test
    void retainsTheControllerDefaultSort() throws Exception {
        mvc.perform(get("/api/dictDetail").param("page", "1").param("size", "2"))
                .andExpect(status().isOk());

        verify(service).queryAll(any(DictDetailQueryCriteria.class), eq(PageRequest.of(1, 2, Sort.by("dictSort"))));
    }

    @Test
    void rejectsAnUnknownFieldOrMalformedDirectionBeforeCallingTheService() throws Exception {
        for (String sort : new String[]{"dict.unknown,asc", "id, desc"}) {
            mvc.perform(get("/api/dictDetail").param("page", "1").param("size", "2").param("sort", sort))
                    .andExpect(status().isBadRequest());
        }

        verifyNoInteractions(service);
    }
}
