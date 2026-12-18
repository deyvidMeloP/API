package com.Kabum.Kabum;

import com.Kabum.catalog.query.CatalogQueryRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class CartBatchTests {
    @Test void twentyItemsUseOneBoundedVisibleBatch() {
        var jdbc=mock(NamedParameterJdbcTemplate.class);
        var repository=new CatalogQueryRepository(jdbc,new ObjectMapper());
        var ids=java.util.stream.IntStream.rangeClosed(1,20).boxed().toList();
        when(jdbc.query(anyString(),any(SqlParameterSource.class),any(RowMapper.class))).thenReturn(List.of());
        assertTrue(repository.cartProducts(ids).isEmpty());
        verify(jdbc,times(1)).query(argThat(sql->sql.contains("ANY(CAST(:cartIds AS integer[]))")&&sql.contains("c.published AND cp.visible")),argThat((SqlParameterSource parameters)->Arrays.equals(ids.toArray(Integer[]::new),(Integer[])parameters.getValue("cartIds"))),any(RowMapper.class));
        verifyNoMoreInteractions(jdbc);
    }
}
