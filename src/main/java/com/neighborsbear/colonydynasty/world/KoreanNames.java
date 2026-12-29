package com.neighborsbear.colonydynasty.world;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.minecolonies.api.colony.CitizenNameFile;
import com.neighborsbear.colonydynasty.ColonyDynasty;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;

/**
 * 영어 이름을 한글로 바꾸는 표. 표는 클래스 경로의 data/colonydynasty/names_ko.json에서 한 번 읽는다.
 * 양식마다 {원문: 한글} 표가 있고, 먼저 나온 양식이 우선이다.
 */
public final class KoreanNames {
    private static final String DEFAULT = "default";
    private static final String PATH = "/data/colonydynasty/names_ko.json";
    /** 마인콜로니의 이름 목록을 바꾼 결과. 원래 목록을 키로 해서, 데이터가 다시 읽히면 새 목록과 함께 다시 만든다. */
    private static final Map<CitizenNameFile, CitizenNameFile> FILES = Collections.synchronizedMap(new WeakHashMap<>());
    private static volatile Map<String, Map<String, String>> forms;

    private KoreanNames() {
    }

    private static Map<String, Map<String, String>> forms() {
        Map<String, Map<String, String>> loaded = forms;
        if (loaded != null) {
            return loaded;
        }
        loaded = new LinkedHashMap<>();
        try (InputStream in = KoreanNames.class.getResourceAsStream(PATH); Reader reader = new InputStreamReader(Objects.requireNonNull(in), StandardCharsets.UTF_8)) {
            for (Map.Entry<String, JsonElement> form : JsonParser.parseReader(reader).getAsJsonObject().entrySet()) {
                Map<String, String> table = new HashMap<>();
                for (Map.Entry<String, JsonElement> pair : form.getValue().getAsJsonObject().entrySet()) {
                    table.put(pair.getKey(), pair.getValue().getAsString());
                }
                loaded.put(form.getKey(), table);
            }
        } catch (IOException | NullPointerException error) {
            ColonyDynasty.LOGGER.error("Could not read the Korean names {}", PATH, error);
        }
        forms = loaded;
        return loaded;
    }

    /** 낱말 하나를 바꾼다. 양식 표, 그다음 default, 그다음 나머지 표 순서다. 모르는 낱말은 그대로다. */
    public static String word(String form, String english) {
        if (english.isEmpty()) {
            return english;
        }
        Map<String, Map<String, String>> all = forms();
        if (form != null && all.containsKey(form)) {
            String found = all.get(form).get(english);
            if (found != null) {
                return found;
            }
        }
        String found = all.getOrDefault(DEFAULT, Map.of()).get(english);
        if (found != null) {
            return found;
        }
        for (Map<String, String> table : all.values()) {
            found = table.get(english);
            if (found != null) {
                return found;
            }
        }
        return english;
    }

    /** 띄어쓰기로 나눈 낱말마다 바꾼다. "A." 같은 가운데 글자는 표에 없으니 그대로 남는다. */
    public static String convert(String form, String text) {
        String[] words = text.split(" ", -1);
        for (int i = 0; i < words.length; i++) {
            words[i] = word(form, words[i]);
        }
        return String.join(" ", words);
    }

    /** 사람 이름("이름 성")을 바꾼다. 앞말은 성별의 이름 표, 뒷말은 가문 표다. */
    public static String person(String name, boolean female) {
        int space = name.lastIndexOf(' ');
        if (space < 0) {
            return word(female ? "dynasty-women" : "dynasty-men", name);
        }
        return word(female ? "dynasty-women" : "dynasty-men", name.substring(0, space)) + " " + word("dynasty-families", name.substring(space + 1));
    }

    /** 마인콜로니의 이름 목록을 한글로 바꾼 것. parts와 order는 그대로다. 같은 목록은 한 번만 만든다. */
    public static CitizenNameFile file(CitizenNameFile original) {
        return FILES.computeIfAbsent(original, o -> new CitizenNameFile(o.parts, o.order, all(o.maleFirstNames), all(o.femalefirstNames), all(o.surnames)));
    }

    private static List<String> all(List<String> names) {
        List<String> out = new ArrayList<>(names.size());
        for (String name : names) {
            out.add(convert(null, name));
        }
        return out;
    }

    /** 데이터가 다시 읽히면 표와 바꾼 목록을 버린다. */
    public static void forget() {
        forms = null;
        FILES.clear();
    }

    /** 데이터팩이 다시 읽힐 때 부르는 신호. 준비할 것은 없다. */
    public static final class Reloader extends SimplePreparableReloadListener<Void> {
        @Override
        protected Void prepare(ResourceManager manager, ProfilerFiller profiler) {
            return null;
        }

        @Override
        protected void apply(Void nothing, ResourceManager manager, ProfilerFiller profiler) {
            forget();
        }
    }
}
