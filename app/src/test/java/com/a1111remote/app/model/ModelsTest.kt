package com.a1111remote.app.model

import org.junit.Assert.*
import org.junit.Test

class ModelsTest {
    @Test fun `float artifacts are removed from display and payload`() {
        val scale = 1.600000023841858.toFloat()
        assertEquals("1.6", scale.decimalText())
        val settings = GenerationSettings(hiresEnabled = true, hiresScale = scale,
            hiresDenoising = .35f, seed = -1L)
        assertEquals(1.6, settings.toPayload().getDouble("hr_scale"), 0.0)
        assertEquals(.35, settings.toPayload().getDouble("denoising_strength"), 0.0)
        assertEquals(1.6, settings.toJson().getDouble("hiresScale"), 0.0)
        assertEquals(-1L, settings.toPayload().getLong("seed"))
        assertEquals(settings, GenerationSettings.fromJson(settings.toJson()))
    }

    @Test fun `batch count and size use different API keys`() {
        val settings = GenerationSettings(batchCount = 4, batchSize = 2)
        val json = settings.toPayload()
        assertEquals(4, json.getInt("n_iter"))
        assertEquals(2, json.getInt("batch_size"))
        assertEquals(8, settings.batchCount * settings.batchSize)
        assertEquals(settings, GenerationSettings.fromJson(settings.toJson()))
    }

    @Test fun `older saved settings default to one batch count`() {
        val json = org.json.JSONObject().put("batchSize", 3)
        val recovered = GenerationSettings.fromJson(json)
        assertEquals(1, recovered.batchCount)
        assertEquals(3, recovered.batchSize)
    }

    @Test fun `txt2img payload with adetailer`() {
        val settings = GenerationSettings(prompt="test", checkpoint="my-model", adetailer=AdetailerSettings(enabled=true))
        val json = settings.toPayload()
        assertEquals("test", json.getString("prompt"))
        assertEquals("my-model", json.getJSONObject("override_settings").getString("sd_model_checkpoint"))
        val args = json.getJSONObject("alwayson_scripts").getJSONObject("ADetailer").getJSONArray("args")
        assertTrue(args.getBoolean(0))
        assertFalse(args.getBoolean(1))
        assertEquals("face_yolov8n.pt", args.getJSONObject(2).getString("ad_model"))
    }

    @Test fun `Hires second pass steps use the correct API key and persist`() {
        val custom = GenerationSettings(hiresEnabled = true, steps = 30, hiresSteps = 12)
        assertEquals(30, custom.toPayload().getInt("steps"))
        assertEquals(12, custom.toPayload().getInt("hr_second_pass_steps"))
        assertEquals(custom, GenerationSettings.fromJson(custom.toJson()))
        val reuse = GenerationSettings(hiresEnabled = true)
        assertEquals(0, reuse.toPayload().getInt("hr_second_pass_steps"))
        assertEquals(0, GenerationSettings.fromJson(org.json.JSONObject()).hiresSteps)
        assertFalse(GenerationSettings().toPayload().has("hr_second_pass_steps"))
    }

    @Test fun `roundtrip settings`() {
        val start = GenerationSettings(width=832, adetailer=AdetailerSettings(enabled=true, confidence=0.55f))
        assertEquals(start, GenerationSettings.fromJson(start.toJson()))
    }

    @Test fun `adetailer not sent when off`() {
        assertFalse(GenerationSettings().toPayload().has("alwayson_scripts"))
    }
    @Test fun `adetailer face and hand are independently toggleable`() {
        val settings = GenerationSettings(
            adetailer = AdetailerSettings(enabled = true, model = "face_yolov8n.pt"),
            additionalAdetailers = listOf(AdetailerSettings(enabled = false, model = "hand_yolov8n.pt"))
        )
        val args = settings.toPayload().getJSONObject("alwayson_scripts")
            .getJSONObject("ADetailer").getJSONArray("args")
        assertEquals(4, args.length())
        assertTrue(args.getJSONObject(2).getBoolean("ad_tab_enable"))
        assertFalse(args.getJSONObject(3).getBoolean("ad_tab_enable"))
        val handOnly = settings.copy(adetailer = settings.adetailer.copy(enabled = false),
            additionalAdetailers = listOf(settings.additionalAdetailers[0].copy(enabled = true)))
        val handArgs = handOnly.toPayload().getJSONObject("alwayson_scripts")
            .getJSONObject("ADetailer").getJSONArray("args")
        assertFalse(handArgs.getJSONObject(2).getBoolean("ad_tab_enable"))
        assertTrue(handArgs.getJSONObject(3).getBoolean("ad_tab_enable"))
        assertEquals(handOnly, GenerationSettings.fromJson(handOnly.toJson()))
    }

    @Test fun `img2img and Extras settings can be serialized`() {
        val settings = GenerationSettings(img2imgDenoising = .45f)
        assertEquals(settings, GenerationSettings.fromJson(settings.toJson()))
        val extras = ExtrasSettings(upscaler = "Lanczos", scale = 3f, gfpgan = .2f)
        assertEquals(extras, ExtrasSettings.fromJson(extras.toJson()))
    }

}
