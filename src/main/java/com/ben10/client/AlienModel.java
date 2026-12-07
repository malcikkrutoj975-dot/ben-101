package com.ben10.client;

import com.ben10.Alien;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.model.Dilation;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Модель пришельца, собранная из JSON (assets/ben10/alien_models/*.json).
 * JSON создаёт tools/generate_assets.py вместе с текстурами.
 */
public final class AlienModel {
    private static final Map<Alien, AlienModel> CACHE = new EnumMap<>(Alien.class);
    private static final ModelPart DUMMY = new ModelPart(List.of(), Map.of());

    public final ModelPart root;
    private final Map<String, ModelPart> parts = new HashMap<>();
    private final Map<String, float[]> defaults = new HashMap<>();

    private AlienModel(ModelPart root) {
        this.root = root;
    }

    public static AlienModel get(Alien alien) {
        AlienModel m = CACHE.get(alien);
        if (m == null) {
            m = load(alien);
            CACHE.put(alien, m);
        }
        return m;
    }

    /** Часть по имени; если такой нет - безопасная пустышка. */
    public ModelPart part(String name) {
        ModelPart p = parts.get(name);
        return p == null ? DUMMY : p;
    }

    public boolean has(String name) {
        return parts.containsKey(name);
    }

    /** Вернуть все части в исходную позу (вызывать перед каждой анимацией). */
    public void reset() {
        for (Map.Entry<String, ModelPart> e : parts.entrySet()) {
            ModelPart p = e.getValue();
            float[] d = defaults.get(e.getKey());
            p.pivotX = d[0];
            p.pivotY = d[1];
            p.pivotZ = d[2];
            p.pitch = d[3];
            p.yaw = d[4];
            p.roll = d[5];
            p.xScale = 1.0F;
            p.yScale = 1.0F;
            p.zScale = 1.0F;
            p.visible = true;
        }
    }

    private static AlienModel load(Alien alien) {
        String path = "/assets/ben10/alien_models/" + alien.id + ".json";
        try (InputStream in = AlienModel.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("Нет файла модели: " + path);
            }
            JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonArray ts = o.getAsJsonArray("texture_size");
            int texW = ts.get(0).getAsInt();
            int texH = ts.get(1).getAsInt();

            ModelData data = new ModelData();
            Map<String, ModelPartData> byName = new HashMap<>();
            Map<String, List<String>> paths = new HashMap<>();
            byName.put("root", data.getRoot());
            paths.put("root", new ArrayList<>());
            List<String> order = new ArrayList<>();

            for (JsonElement el : o.getAsJsonArray("parts")) {
                JsonObject po = el.getAsJsonObject();
                String name = po.get("name").getAsString();
                String parent = po.get("parent").getAsString();
                JsonArray pv = po.getAsJsonArray("pivot");
                JsonArray rt = po.getAsJsonArray("rotation");

                ModelPartBuilder b = ModelPartBuilder.create();
                for (JsonElement be : po.getAsJsonArray("boxes")) {
                    JsonObject bo = be.getAsJsonObject();
                    JsonArray uv = bo.getAsJsonArray("uv");
                    JsonArray org = bo.getAsJsonArray("origin");
                    JsonArray sz = bo.getAsJsonArray("size");
                    float infl = bo.get("inflate").getAsFloat();
                    b.uv(uv.get(0).getAsInt(), uv.get(1).getAsInt());
                    b.cuboid(org.get(0).getAsFloat(), org.get(1).getAsFloat(), org.get(2).getAsFloat(),
                            sz.get(0).getAsFloat(), sz.get(1).getAsFloat(), sz.get(2).getAsFloat(), new Dilation(infl));
                }
                ModelTransform tr = ModelTransform.of(
                        pv.get(0).getAsFloat(), pv.get(1).getAsFloat(), pv.get(2).getAsFloat(),
                        (float) Math.toRadians(rt.get(0).getAsFloat()),
                        (float) Math.toRadians(rt.get(1).getAsFloat()),
                        (float) Math.toRadians(rt.get(2).getAsFloat()));
                ModelPartData child = byName.get(parent).addChild(name, b, tr);
                byName.put(name, child);
                List<String> p2 = new ArrayList<>(paths.get(parent));
                p2.add(name);
                paths.put(name, p2);
                order.add(name);
            }

            ModelPart root = TexturedModelData.of(data, texW, texH).createModel();
            AlienModel model = new AlienModel(root);
            for (String name : order) {
                ModelPart mp = root;
                for (String seg : paths.get(name)) {
                    mp = mp.getChild(seg);
                }
                model.parts.put(name, mp);
                model.defaults.put(name, new float[]{mp.pivotX, mp.pivotY, mp.pivotZ, mp.pitch, mp.yaw, mp.roll});
            }
            return model;
        } catch (IOException e) {
            throw new IllegalStateException("Не удалось прочитать модель " + path, e);
        }
    }
}
