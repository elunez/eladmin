package vip.eladmin.common.utils;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PageUtilTest {

    private final List<Integer> rows = Arrays.asList(1, 2, 3, 4, 5);

    @Test
    void slicesZeroBasedPagesAndKeepsTheLastPartialPage() {
        assertEquals(Arrays.asList(1, 2), PageUtil.paging(0, 2, rows));
        assertEquals(Arrays.asList(3, 4), PageUtil.paging(1, 2, rows));
        assertEquals(Collections.singletonList(5), PageUtil.paging(2, 2, rows));
    }

    @Test
    void handlesEmptyPagesAndInvalidPaginationBounds() {
        assertTrue(PageUtil.paging(0, 10, Collections.emptyList()).isEmpty());
        assertTrue(PageUtil.paging(1, rows.size(), rows).isEmpty());
        assertTrue(PageUtil.paging(Integer.MAX_VALUE, 10, rows).isEmpty());
        assertTrue(PageUtil.paging(0, 0, rows).isEmpty());
        assertEquals(Arrays.asList(1, 2), PageUtil.paging(-1, 2, rows));
    }
}
