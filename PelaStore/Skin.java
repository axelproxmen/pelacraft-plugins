package uy.pelacraft;

import com.google.gson.JsonParser;
import java.util.*;
import java.nio.charset.StandardCharsets;

final class Skin {
    static String hash(String url) {
        if(url==null || !url.matches("https?://textures[.]minecraft[.]net/texture/[a-f0-9]{64}")) return "";
        return url.substring(url.lastIndexOf('/')+1);
    }

    static String property(String value) {
        if(value==null || value.length()>16384) return "";
        try {
            var json = new String(Base64.getDecoder().decode(value),StandardCharsets.UTF_8);
            return hash(JsonParser.parseString(json).getAsJsonObject().getAsJsonObject("textures")
                .getAsJsonObject("SKIN").get("url").getAsString());
        } catch(RuntimeException invalid) {return "";}
    }

    // Solo consulta la asignación persistida por UUID. Nunca busca una cuenta por nick.
    static String selected(ClassLoader loader, UUID id) throws ReflectiveOperationException {
        var provider=loader.loadClass("net.skinsrestorer.api.SkinsRestorerProvider");
        var api=provider.getMethod("get").invoke(null);
        var method=provider.getMethod("get").getReturnType().getMethod("getPlayerStorage");
        var storage=method.invoke(api);
        var skin=(Optional<?>)method.getReturnType().getMethod("getSkinOfPlayer",UUID.class).invoke(storage,id);
        if(skin.isEmpty()) return "";
        var prop=skin.get();
        return property((String)prop.getClass().getMethod("getValue").invoke(prop));
    }
}
