package com.example.pakredirect;

import org.json.JSONArray;
import org.json.JSONObject;

/** Only describe parameters actually declared by the verified workflow. */
final class RyluxPlanSummary {
    private RyluxPlanSummary() {}

    static String equipment(JSONObject profile) {
        boolean white = profile.optBoolean("coraflow.equipment.sellWhite", true);
        boolean blue = profile.optBoolean("coraflow.equipment.sellBlue", true);
        if (!white && !blue) return "不出售装备";
        String quality = white && blue ? "白装、蓝装" : white ? "白装" : "蓝装";
        if (blue && profile.optBoolean("coraflow.equipment.keepBlueRecovery", true))
            quality += "（保留回复蓝装）";
        return quality;
    }

    static String verified(JSONObject bindings, JSONObject profile) {
        JSONObject fixed = bindings.optJSONObject("fixed");
        String route = "路线由脚本控制，面板坐标未确认生效";
        if (fixed != null && !fixed.optString("route.map_name").isEmpty()
                && fixed.has("route.x") && fixed.has("route.y")) {
            route = "脚本固定路线：" + fixed.optString("route.map_name")
                    + "（" + fixed.optString("route.x") + ", " + fixed.optString("route.y") + "）";
        }
        JSONArray variables = bindings.optJSONArray("variables");
        boolean white = false, blue = false, recovery = false;
        if (variables != null) for (int i = 0; i < variables.length(); i++) {
            JSONObject variable = variables.optJSONObject(i);
            if (variable == null) continue;
            JSONArray targets = variable.optJSONArray("targets");
            if (targets == null || targets.length() == 0) continue;
            switch (variable.optString("id")) {
                case "equipment.sellWhite": white = true; break;
                case "equipment.sellBlue": blue = true; break;
                case "equipment.keepBlueRecovery": recovery = true; break;
            }
        }
        String sale = white && blue && recovery
                ? "面板出售规则：" + equipment(profile)
                : "出售规则由脚本决定，面板品质未确认生效";
        return route + "\n" + sale;
    }
}
