package vip.eladmin.system.model;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.node.ObjectNode;
import vip.eladmin.common.utils.JsonUtils;
import vip.eladmin.system.model.entity.Menu;
import vip.eladmin.system.model.resp.MenuDto;

import static org.junit.jupiter.api.Assertions.*;

class MenuJsonTest {

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void editingMenuRoundTripsOnlyOneIFrameProperty(boolean original) {
        MenuDto menu = new MenuDto();
        menu.setIFrame(original);
        ObjectNode form = (ObjectNode) JsonUtils.readTree(JsonUtils.toJson(menu));

        assertTrue(form.has("iFrame"));
        assertFalse(form.has("IFrame"));
        assertEquals(original, form.get("iFrame").asBoolean());

        form.put("iFrame", !original);
        Menu updated = JsonUtils.fromJson(form.toString(), Menu.class);
        assertEquals(!original, updated.getIFrame());
    }
}
