package com.example.pakredirect;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public class RyluxPlanSummaryTest {
    @Test public void oldAndNewSwitchesAreNotInterchanged() throws Exception {
        JSONObject profile = new JSONObject().put("出售装备", false);
        assertEquals("白装、蓝装（保留回复蓝装）", RyluxPlanSummary.equipment(profile));
        profile.put("coraflow.equipment.sellWhite", false);
        profile.put("coraflow.equipment.keepBlueRecovery", false);
        assertEquals("蓝装", RyluxPlanSummary.equipment(profile));
        profile.put("coraflow.equipment.sellBlue", false);
        assertEquals("不出售装备", RyluxPlanSummary.equipment(profile));
        profile.put("coraflow.equipment.sellWhite", true);
        assertEquals("白装", RyluxPlanSummary.equipment(profile));
    }

    @Test public void signedRouteTakesPrecedenceOverDeviceFields() throws Exception {
        JSONObject profile = new JSONObject().put("挂机点x", "777").put("挂机点地图", 1);
        JSONObject fixed = new JSONObject().put("route.map_name", "崇城野外")
                .put("route.x", 100).put("route.y", 200);
        JSONObject bindings = new JSONObject().put("fixed", fixed);
        String summary = RyluxPlanSummary.verified(bindings, profile);
        assertTrue(summary.contains("崇城野外（100, 200）"));
        assertFalse(summary.contains("777"));
        assertTrue(summary.contains("品质未确认生效"));
        JSONArray variables = new JSONArray();
        for (String key : new String[]{"sellWhite", "sellBlue", "keepBlueRecovery"}) {
            variables.put(new JSONObject().put("id", "equipment." + key)
                    .put("targets", new JSONArray().put(new JSONObject().put("node_id","node_111"))));
        }
        bindings.put("variables", variables);
        assertTrue(RyluxPlanSummary.verified(bindings, profile).contains("白装、蓝装"));
    }

    @Test public void unknownWorkflowNeverPromisesCustomCoordinates() {
        String summary = RyluxPlanSummary.verified(new JSONObject(), new JSONObject());
        assertTrue(summary.contains("面板坐标未确认生效"));
        assertTrue(summary.contains("面板品质未确认生效"));
    }
}
