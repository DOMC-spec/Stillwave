package io.domc.stillwave;

/** Presentation names keyed by stable catalog ID, not array position or raw resource name. */
final class LayerLabels {
    private LayerLabels(){}
    static String title(String key){
        switch(key){
            case "rain":return "Дождь";
            case "ocean":return "Океан";
            case "forest":return "Лес";
            case "wind":return "Ветер";
            case "white_noise":return "Белый шум";
            case "brown_noise":return "Коричневый шум";
            case "sleep_music":return "Музыка для сна · генератор";
            case "wake_music":return "Музыка пробуждения · генератор";
            case "pink_noise":return "Розовый шум";
            case "storm":return "Гроза";
            case "creek":return "Ручей";
            case "fireplace":return "Камин";
            case "night_forest":return "Ночной лес";
            case "window_rain":return "Дождь по окну";
            case "recorded_sleep":return "Фон для сна · запись";
            case "recorded_relax":return "Фон для отдыха · запись";
            case "sleep_recording":return "Тихие окна · запись";
            case "wake_recording":return "За окном светает · запись";
            default:return "Слой · "+key;
        }
    }
}
