package com.vexelflow.player.model

import android.content.Context
import org.json.JSONObject

data class CcParams(
    val presetName: String = "Original",
    val brightness: Float = 0f,
    val contrast: Float = 1.0f,
    val saturation: Float = 1.0f,
    val temperature: Float = 0f,
    val sharpness: Float = 0f,
    val brightnessOn: Boolean = true,
    val contrastOn: Boolean = true,
    val saturationOn: Boolean = true,
    val temperatureOn: Boolean = true,
    val sharpnessOn: Boolean = true
) {
    fun effBrightness(): Float = if (brightnessOn) brightness else 0f
    fun effContrast(): Float = if (contrastOn) contrast else 1.0f
    fun effSaturation(): Float = if (saturationOn) saturation else 1.0f
    fun effTemperature(): Float = if (temperatureOn) temperature else 0f
    fun effSharpness(): Float = if (sharpnessOn) sharpness else 0f
}

object CcPresets {
    val Original = CcParams(presetName = "Original")
    val AnimeNitido = CcParams(
        presetName = "Anime nítido",
        brightness = 0.02f,
        contrast = 1.18f,
        saturation = 1.22f,
        temperature = -0.04f,
        sharpness = 0.55f
    )
    val AzulCielo = CcParams(
        presetName = "Azul / Cielo",
        brightness = 0.03f,
        contrast = 1.12f,
        saturation = 1.16f,
        temperature = -0.24f,
        sharpness = 0.25f
    )
    val AnimeOscuro = CcParams(
        presetName = "Anime oscuro",
        brightness = -0.06f,
        contrast = 1.28f,
        saturation = 1.12f,
        temperature = -0.08f,
        sharpness = 0.35f
    )
    val CineCalido = CcParams(
        presetName = "Cine cálido",
        brightness = -0.02f,
        contrast = 1.20f,
        saturation = 1.08f,
        temperature = 0.18f,
        sharpness = 0.20f
    )

    val all = listOf(Original, AnimeNitido, AzulCielo, AnimeOscuro, CineCalido)
}

object CcFolderStore {
    private const val PREFS = "vexel_cc_folder_prefs"

    private fun toJson(params: CcParams): String = JSONObject().apply {
        put("presetName", params.presetName)
        put("brightness", params.brightness.toDouble())
        put("contrast", params.contrast.toDouble())
        put("saturation", params.saturation.toDouble())
        put("temperature", params.temperature.toDouble())
        put("sharpness", params.sharpness.toDouble())
        put("brightnessOn", params.brightnessOn)
        put("contrastOn", params.contrastOn)
        put("saturationOn", params.saturationOn)
        put("temperatureOn", params.temperatureOn)
        put("sharpnessOn", params.sharpnessOn)
    }.toString()

    fun saveForFolders(context: Context, folderKeys: List<String>, params: CcParams) {
        if (folderKeys.isEmpty()) return
        val raw = toJson(params)
        val ed = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        folderKeys.forEach { ed.putString(it, raw) }
        ed.apply()
    }

    fun loadForFolder(context: Context, folderKey: String, fallbackName: String? = null): CcParams? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString(folderKey, null)
            ?: fallbackName?.let { prefs.getString(it, null) }
            ?: return null
        return runCatching {
            val j = JSONObject(raw)
            CcParams(
                presetName = j.optString("presetName", "Personalizado"),
                brightness = j.optDouble("brightness", 0.0).toFloat(),
                contrast = j.optDouble("contrast", 1.0).toFloat(),
                saturation = j.optDouble("saturation", 1.0).toFloat(),
                temperature = j.optDouble("temperature", 0.0).toFloat(),
                sharpness = j.optDouble("sharpness", 0.0).toFloat(),
                brightnessOn = j.optBoolean("brightnessOn", true),
                contrastOn = j.optBoolean("contrastOn", true),
                saturationOn = j.optBoolean("saturationOn", true),
                temperatureOn = j.optBoolean("temperatureOn", true),
                sharpnessOn = j.optBoolean("sharpnessOn", true)
            )
        }.getOrNull()
    }

    fun getConfiguredFolderKeys(context: Context): Set<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).all.keys

    fun clearForFolder(context: Context, folderKey: String, fallbackName: String? = null) {
        val ed = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        ed.remove(folderKey)
        if (!fallbackName.isNullOrBlank()) ed.remove(fallbackName)
        ed.apply()
    }
}
