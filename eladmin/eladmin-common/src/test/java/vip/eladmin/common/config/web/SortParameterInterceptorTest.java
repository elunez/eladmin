package vip.eladmin.common.config.web;

import vip.eladmin.common.annotation.AllowedSortFields;
import vip.eladmin.common.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.data.web.SortHandlerMethodArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.Collections;
import java.util.stream.Collectors;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SortParameterInterceptorTest {

    private MockMvc mvc;

    @BeforeEach
    void configureMvc() {
        SortHandlerMethodArgumentResolver resolver = new SortHandlerMethodArgumentResolver();
        resolver.setSortParameter("order");
        mvc = MockMvcBuilders.standaloneSetup(new SortedEndpoint())
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver(resolver), resolver)
                .addInterceptors(new SortParameterInterceptor("order", () -> resolver))
                .build();
    }

    @Test
    void acceptsRepeatedAndCompoundSortParameters() throws Exception {
        mvc.perform(get("/page").param("order", "dictSort,asc", "owner.name,id,desc,IgnoreCase"))
                .andExpect(status().isOk())
                .andExpect(content().string("dictSort=ASC/false,owner.name=DESC/true,id=DESC/true"));
    }

    @Test
    void rejectsInvalidOrExcessiveSortFields() throws Exception {
        for (String expression : new String[]{"owner..name,asc", "owner.unknown,asc", "id, desc",
                String.join(",", Collections.nCopies(17, "id")) + ",asc",
                String.join("", Collections.nCopies(257, "a"))}) {
            mvc.perform(get("/page").param("order", expression)).andExpect(status().isBadRequest());
        }
    }

    @Test
    void readsTheConfiguredSortParameterAndQualifier() throws Exception {
        mvc.perform(get("/secondary").param("secondary_order", "owner.name,asc"))
                .andExpect(status().isOk())
                .andExpect(content().string("owner.name=ASC/false"));
        mvc.perform(get("/secondary").param("secondary_order", "owner.unknown,asc"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void preservesDefaultSortWhenTheClientOmitsSort() throws Exception {
        mvc.perform(get("/page"))
                .andExpect(status().isOk())
                .andExpect(content().string("dictSort=ASC/false"));
    }

    @RestController
    static class SortedEndpoint {

        @GetMapping("/page")
        public String page(@AllowedSortFields({"id", "dictSort", "owner.name"})
                           @PageableDefault(sort = "dictSort") Pageable pageable) {
            return render(pageable.getSort());
        }

        @GetMapping("/secondary")
        public String secondary(@Qualifier("secondary") @AllowedSortFields("owner.name") Sort sort) {
            return render(sort);
        }

        private String render(Sort sort) {
            return sort.stream()
                    .map(order -> order.getProperty() + "=" + order.getDirection() + "/" + order.isIgnoreCase())
                    .collect(Collectors.joining(","));
        }
    }
}
