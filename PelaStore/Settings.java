package uy.pelacraft;

import java.util.Map;

record Settings(String prefix, int interval, int cooldown, boolean process, boolean placeholders) {
    static Settings read(Map<String,Object> values) {
        if (!(values.get("prefijo") instanceof String label) || label.isBlank() || label.length()>30
                || label.chars().anyMatch(Character::isISOControl)
                || !(values.get("intervalo") instanceof Integer interval) || interval<3 || interval>120
                || !(values.get("espera") instanceof Integer cooldown) || cooldown<10 || cooldown>300
                || !(values.get("procesar") instanceof Boolean process)
                || !(values.get("placeholders") instanceof Boolean placeholders))
            throw new IllegalArgumentException("Revisá los cinco campos de config.yml");
        return new Settings(label.trim(),interval,cooldown,process,placeholders);
    }
}
