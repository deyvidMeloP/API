package com.Kabum.Kabum;

import com.Kabum.catalog.api.*;
import com.Kabum.catalog.home.*;
import com.Kabum.catalog.query.CatalogQueryRepository;
import java.util.*;
import java.util.stream.Stream;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import org.springframework.util.LinkedMultiValueMap;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CatalogHomeTests {
    private final CatalogHomeService service = mock(CatalogHomeService.class);
    private final CatalogHomeController controller = new CatalogHomeController(service, new CatalogFilterParser(new com.fasterxml.jackson.databind.ObjectMapper()));

    private LinkedMultiValueMap<String,String> parameters(String... pairs) {
        var result = new LinkedMultiValueMap<String,String>();
        for (int i=0;i<pairs.length;i+=2) result.add(pairs[i],pairs[i+1]);
        return result;
    }

    @Test void defaultShowcaseIsLimitedAndDoesNotBecomeSearch() {
        controller.showcase("destaque-ninja", parameters());
        verify(service).showcase("destaque-ninja",null,12);
        verifyNoMoreInteractions(service);
    }

    @Test void categoryAndExplicitLimitAreTyped() {
        controller.showcase("most-visited", parameters("categoryId","200","limit","8"));
        verify(service).showcase("most-visited",200,8);
    }

    @ParameterizedTest @ValueSource(strings={"0","-1","25","1.2","NaN","2147483648",""})
    void invalidLimitIsRejected(String limit) {
        assertThrows(CatalogRequestException.class,()->controller.showcase("destaque-ninja",parameters("limit",limit)));
        verifyNoInteractions(service);
    }

    @ParameterizedTest @ValueSource(strings={"a/b","Nome","'OR'","","nome com espaço"})
    void invalidCollectionKeyIsRejected(String key) {
        assertThrows(CatalogRequestException.class,()->controller.showcase(key,parameters()));
        verifyNoInteractions(service);
    }

    @ParameterizedTest @ValueSource(strings={"q","sort","page","facets","manufacturerId"})
    void unsupportedShowcaseQueryIsNotSilentlyIgnored(String key) {
        assertThrows(CatalogRequestException.class,()->controller.showcase("destaque-ninja",parameters(key,"1")));
        verifyNoInteractions(service);
    }

    @Test void duplicateScalarIsRejected() {
        assertThrows(CatalogRequestException.class,()->controller.showcase("destaque-ninja",parameters("categoryId","100","categoryId","200")));
        verifyNoInteractions(service);
    }

    @Test void manufacturersUseSameBoundedContract() {
        controller.manufacturers(parameters("limit","4"));
        verify(service).manufacturers(4);
        assertThrows(CatalogRequestException.class,()->controller.manufacturers(parameters("categoryId","100")));
    }

    @Test void hiddenOrMissingCategoryDoesNotReachShowcaseRepository() {
        var home=mock(CatalogHomeRepository.class);
        var products=mock(CatalogQueryRepository.class);
        var guarded=new CatalogHomeService(home,products);
        when(products.categoryExists(999)).thenReturn(false);
        assertThrows(CatalogRequestException.class,()->guarded.showcase("destaque-ninja",999,12));
        verifyNoInteractions(home);
    }

    @Test void serviceKeepsTheSameRepeatableReadBoundary() throws Exception {
        var policy=CatalogHomeService.class.getAnnotation(org.springframework.transaction.annotation.Transactional.class);
        assertTrue(policy.readOnly());
        assertEquals(org.springframework.transaction.annotation.Isolation.REPEATABLE_READ,policy.isolation());
    }
}
