package com.arwenclient.util;

public final class LangManager {
    public enum Lang {
        EN,
        TR
    }

    private static Lang current = Lang.TR;

    private LangManager() {
    }

    public static Lang getLang() {
        return current;
    }

    public static void toggle() {
        current = (current == Lang.TR) ? Lang.EN : Lang.TR;
    }

    public static String t(String key) {
        if (current == Lang.TR) {
            return switch (key) {
                case "lang_button" -> "Dil: TR";
                case "menu_title" -> "Arwen Client Menü";
                case "autototem" -> "AutoTotem";
                case "elytratarget" -> "ElytraTarget";
                case "bypass" -> "Bypass";
                case "on" -> "AÇIK";
                case "off" -> "KAPALI";
                case "settings" -> "Sağ Tık: Ayarlar";
                case "delay" -> "Gecikme";
                case "predict" -> "Tahmin";
                case "mode" -> "Mod";
                case "pop" -> "Patlama 1ms";
                case "jitter" -> "Jitter";
                default -> key;
            };
        }
        return switch (key) {
            case "lang_button" -> "Language: EN";
            case "menu_title" -> "Arwen Client Menu";
            case "autototem" -> "AutoTotem";
            case "elytratarget" -> "ElytraTarget";
            case "bypass" -> "Bypass";
            case "on" -> "ON";
            case "off" -> "OFF";
            case "settings" -> "R-Click: Settings";
            case "delay" -> "Delay";
            case "predict" -> "Predict";
            case "mode" -> "Mode";
            case "pop" -> "Pop 1ms";
            case "jitter" -> "Jitter";
            default -> key;
        };
    }
}
