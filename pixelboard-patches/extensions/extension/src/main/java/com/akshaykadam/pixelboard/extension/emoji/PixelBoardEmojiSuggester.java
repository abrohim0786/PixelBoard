/**
 * PixelBoard - Gboard Enhancement Mod
 *
 * Maintained and customized by Akshay Kadam (@Akshayykadam)
 * Repository: https://github.com/Akshayykadam/PixelBoard
 * Licensed under the GNU General Public License v3.0 (GPLv3)
 */
package com.akshaykadam.pixelboard.extension.emoji;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Offline contextual emoji suggester for PixelBoard.
 * Maps typed words or trailing draft phrases across English, Hinglish/Benglish ({@code en_in}),
 * Hindi Devanagari, and major international scripts into ready-to-insert emoji suggestions.
 */
public final class PixelBoardEmojiSuggester {
    public static final String LANG_EN = "en";
    public static final String LANG_EN_IN = "en_in";
    public static final String LANG_HI = "hi";
    public static final String LANG_ES = "es";
    public static final String LANG_FR = "fr";
    public static final String LANG_DE = "de";
    public static final String LANG_PT = "pt";
    public static final String LANG_PT_BR = "pt_br";
    public static final String LANG_RU = "ru";
    public static final String LANG_TR = "tr";
    public static final String LANG_ID = "id";
    public static final String LANG_MS = "ms";
    public static final String LANG_PL = "pl";
    public static final String LANG_NL = "nl";
    public static final String LANG_IT = "it";
    public static final String LANG_UK = "uk";
    public static final String LANG_RO = "ro";
    public static final String LANG_CS = "cs";
    public static final String LANG_FA = "fa";
    public static final String LANG_UR = "ur";
    public static final String LANG_FIL = "fil";

    private static final Map<String, String> MAP = new HashMap<String, String>();
    private static final Map<String, String> EN_IN_MAP = new HashMap<String, String>();
    private static final Map<String, String> ES_MAP = new HashMap<String, String>();
    private static final Map<String, String> FR_MAP = new HashMap<String, String>();
    private static final Map<String, String> DE_MAP = new HashMap<String, String>();
    private static final Map<String, String> PT_MAP = new HashMap<String, String>();
    private static final Map<String, String> RU_MAP = new HashMap<String, String>();
    private static final Map<String, String> IT_MAP = new HashMap<String, String>();
    private static final Map<String, String> TR_MAP = new HashMap<String, String>();
    private static final Map<String, String> ID_MAP = new HashMap<String, String>();
    private static final Map<String, String> MS_MAP = new HashMap<String, String>();
    private static final Map<String, String> PL_MAP = new HashMap<String, String>();
    private static final Map<String, String> NL_MAP = new HashMap<String, String>();
    private static final Map<String, String> UK_MAP = new HashMap<String, String>();
    private static final Map<String, String> RO_MAP = new HashMap<String, String>();
    private static final Map<String, String> CS_MAP = new HashMap<String, String>();
    private static final Map<String, String> FA_MAP = new HashMap<String, String>();
    private static final Map<String, String> UR_MAP = new HashMap<String, String>();
    private static final Map<String, String> FIL_MAP = new HashMap<String, String>();

    static {
        addAllTo(MAP,
                "love|\u2764\uFE0F heart|\u2764\uFE0F heartache|\uD83D\uDC94 breakup|\uD83D\uDC94 kiss|\uD83D\uDE18 hug|\uD83E\uDD17 ",
                "happy|\uD83D\uDE0A smile|\uD83D\uDE0A joy|\uD83D\uDE04 excited|\uD83E\uDD29 amazing|\uD83E\uDD29 awesome|\uD83D\uDD25 ",
                "sad|\uD83D\uDE22 cry|\uD83D\uDE2D crying|\uD83D\uDE2D angry|\uD83D\uDE20 mad|\uD83D\uDE21 scared|\uD83D\uDE28 shocked|\uD83D\uDE31 ",
                "haha|\uD83D\uDE02 hahaha|\uD83D\uDE02 lol|\uD83D\uDE02 lmao|\uD83D\uDE02 rofl|\uD83E\uDD23 funny|\uD83D\uDE02 ",
                "thanks|\uD83D\uDE4F please|\uD83D\uDE4F sorry|\uD83D\uDE4F congrats|\uD83C\uDF89 congratulations|\uD83C\uDF89 ",
                "good|\uD83D\uDC4D great|\uD83D\uDC4D ok|\uD83D\uDC4C okay|\uD83D\uDC4C yes|\u2705 no|\u274C perfect|\uD83D\uDC4C ",
                "fire|\uD83D\uDD25 lit|\uD83D\uDD25 cool|\uD83D\uDE0E hot|\uD83E\uDD75 cold|\uD83E\uDD76 tired|\uD83D\uDE29 sleep|\uD83D\uDE34 sleepy|\uD83D\uDE34 ",
                "party|\uD83C\uDF89 celebrate|\uD83E\uDD73 birthday|\uD83C\uDF82 cake|\uD83C\uDF70 gift|\uD83C\uDF81 crown|\uD83D\uDC51 ",
                "coffee|\u2615 tea|\uD83C\uDF75 chai|\u2615 pizza|\uD83C\uDF55 burger|\uD83C\uDF54 tacos|\uD83C\uDF2E hungry|\uD83C\uDF7D\uFE0F food|\uD83C\uDF7D\uFE0F ",
                "water|\uD83D\uDCA7 beer|\uD83C\uDF7A wine|\uD83C\uDF77 cake|\uD83C\uDF70 chocolate|\uD83C\uDF6B donut|\uD83C\uDF69 icecream|\uD83C\uDF66 ",
                "phone|\uD83D\uDCF1 mobile|\uD83D\uDCF1 pixel|\uD83D\uDCF1 keyboard|\u2328\uFE0F pixelboard|\u2328\uFE0F idea|\uD83D\uDCA1 ",
                "home|\uD83C\uDFE0 house|\uD83C\uDFE0 car|\uD83D\uDE97 travel|\u2708\uFE0F flight|\u2708\uFE0F rocket|\uD83D\uDE80 ship|\u26F5 ",
                "music|\uD83C\uDFB5 song|\uD83C\uDFB6 guitar|\uD83C\uDFB8 mic|\uD83C\uDFA4 dance|\uD83D\uDC83 movie|\uD83C\uDFAC game|\uD83C\uDFAE ",
                "money|\uD83D\uDCB0 cash|\uD83D\uDCB5 rich|\uD83E\uDD11 diamond|\uD83D\uDC8E win|\uD83C\uDFC6 trophy|\uD83C\uDFC6 ",
                "sun|\u2600\uFE0F morning|\u2600\uFE0F moon|\uD83C\uDF19 night|\uD83C\uDF19 star|\u2B50 rain|\uD83C\uDF27\uFE0F snow|\u2744\uFE0F ",
                "flower|\uD83C\uDF38 rose|\uD83C\uDF39 tree|\uD83C\uDF33 ocean|\uD83C\uDF0A rainbow|\uD83C\uDF08 cricket|\uD83C\uDFCF football|\u26BD ",
                "dog|\uD83D\uDC36 cat|\uD83D\uDC31 lion|\uD83E\uDD81 butterfly|\uD83E\uDD8B clap|\uD83D\uDC4F robot|\uD83E\uDD16 ghost|\uD83D\uDC7B ",
                "india|\uD83C\uDDEE\uD83C\uDDF3 usa|\uD83C\uDDFA\uD83C\uDDF8 uk|\uD83C\uDDEC\uD83C\uDDE7 hello|\uD83D\uDC4B hi|\uD83D\uDC4B bye|\uD83D\uDC4B ",
                // Hindi Devanagari words
                "\u092A\u094D\u092F\u093E\u0930|\u2764\uFE0F \u0926\u093F\u0932|\u2764\uFE0F \u0916\u0941\u0936|\uD83D\uDE0A \u0927\u0928\u094D\u092F\u0935\u093E\u0926|\uD83D\uDE4F \u0928\u092E\u0938\u094D\u0924\u0947|\uD83D\uDE4F ",
                "\u091A\u093E\u092F|\u2615 \u0915\u0949\u092B\u0940|\u2615 \u092A\u093E\u0928\u0940|\uD83D\uDCA7 \u0916\u093E\u0928\u093E|\uD83C\uDF7D\uFE0F \u0938\u092E\u094B\u0938\u093E|\uD83E\uDD5F ",
                "\u0926\u093F\u0935\u093E\u0932\u0940|\uD83E\uDE94 \u0939\u094B\u0932\u0940|\uD83C\uDFA8 \u0908\u0926|\uD83C\uDF19 \u092C\u0927\u093E\u0908|\uD83C\uDF89 \u091C\u0928\u094D\u092E\u0926\u093F\u0928|\uD83C\uDF82 ",
                "\u0905\u091A\u094D\u091B\u093E|\uD83D\uDC4D \u092C\u0922\u093C\u093F\u092F\u093E|\uD83D\uDC4C \u092E\u0938\u094D\u0924|\uD83D\uDD25 \u0915\u094D\u0930\u093F\u0915\u0947\u091F|\uD83C\uDFCF \u092D\u093E\u0930\u0924|\uD83C\uDDEE\uD83C\uDDF3 ",
                "\u0938\u0941\u092C\u0939|\u2600\uFE0F \u0930\u093E\u0924|\uD83C\uDF19 \u092C\u093E\u0930\u093F\u0936|\uD83C\uDF27\uFE0F \u0918\u0930|\uD83C\uDFE0 \u092B\u0942\u0932|\uD83C\uDF38 ",
                // Arabic words
                "\u0645\u0628\u0631\u0648\u0643|\uD83C\uDF89 \u062D\u0628\u064A\u0628\u064A|\u2764\uFE0F \u0636\u062D\u0643|\uD83D\uDE02 \u0642\u0647\u0648\u0629|\u2615 \u0634\u0627\u064A|\uD83C\uDF75 \u0646\u0627\u0631|\uD83D\uDD25 \u062A\u0645\u0627\u0645|\uD83D\uDC4D \u0633\u0644\u0627\u0645|\uD83D\uDC4B "
        );

        for (int i = 2; i <= 25; i++) {
            char[] rep = new char[i];
            Arrays.fill(rep, '\u0647');
            MAP.put(new String(rep), "\uD83D\uDE02");
        }

        // English (India): Hinglish, Benglish, and Pan-India Roman triggers
        addAllTo(EN_IN_MAP,
                "namaste|\uD83D\uDE4F namaskar|\uD83D\uDE4F nomoshkar|\uD83D\uDE4F vanakkam|\uD83D\uDE4F namaskaram|\uD83D\uDE4F pranam|\uD83D\uDE4F ",
                "shukriya|\uD83D\uDE4F dhanyavaad|\uD83D\uDE4F dhanyawad|\uD83D\uDE4F dhonnobad|\uD83D\uDE4F nandri|\uD83D\uDE4F ",
                "chai|\u2615 biryani|\uD83C\uDF5B biriyani|\uD83C\uDF5B roti|\uD83E\uDED3 paratha|\uD83E\uDED3 samosa|\uD83E\uDD5F mithai|\uD83C\uDF6C mishti|\uD83C\uDF6C ",
                "khana|\uD83C\uDF7D\uFE0F khabar|\uD83C\uDF7D\uFE0F tiffin|\uD83C\uDF7D\uFE0F paani|\uD83D\uDCA7 jol|\uD83D\uDCA7 ",
                "diwali|\uD83E\uDE94 deepavali|\uD83E\uDE94 diya|\uD83E\uDE94 puja|\uD83E\uDE94 pujo|\uD83E\uDE94 holi|\uD83C\uDFA8 eid|\uD83C\uDF19 ramzan|\uD83C\uDF19 navratri|\uD83E\uDE94 ganpati|\uD83E\uDE94 rakhi|\uD83C\uDF81 ",
                "bhalo|\uD83D\uDE0A valo|\uD83D\uDE0A khush|\uD83D\uDE0A khushi|\uD83D\uDE0A majama|\uD83D\uDE0A sukham|\uD83D\uDE0A ",
                "bhalobashi|\u2764\uFE0F pyaar|\u2764\uFE0F pyar|\u2764\uFE0F mohabbat|\u2764\uFE0F ishq|\u2764\uFE0F dil|\u2764\uFE0F ",
                "hasi|\uD83D\uDE02 hashi|\uD83D\uDE02 mazaak|\uD83D\uDE02 mazak|\uD83D\uDE02 rona|\uD83D\uDE2D kanna|\uD83D\uDE2D udaas|\uD83D\uDE22 dukh|\uD83D\uDE22 kosto|\uD83D\uDE22 gussa|\uD83D\uDE20 neend|\uD83D\uDE34 ghum|\uD83D\uDE34 ",
                "bhai|\uD83E\uDD1D bhaiya|\uD83E\uDD1D dada|\uD83E\uDD1D dost|\uD83E\uDD1D yaar|\uD83E\uDD1D bondhu|\uD83E\uDD1D macha|\uD83E\uDD1D machan|\uD83E\uDD1D paaji|\uD83E\uDD1D bhau|\uD83E\uDD1D ",
                "theek|\uD83D\uDC4D thik|\uD83D\uDC4D accha|\uD83D\uDC4D acha|\uD83D\uDC4D badiya|\uD83D\uDC4C badhiya|\uD83D\uDC4C ",
                "mast|\uD83D\uDD25 zabardast|\uD83D\uDD25 jhakaas|\uD83D\uDD25 darun|\uD83D\uDD25 fatafati|\uD83D\uDD25 adipoli|\uD83D\uDD25 pwoli|\uD83D\uDD25 ",
                "paisa|\uD83D\uDCB0 paise|\uD83D\uDCB0 rupee|\uD83D\uDCB0 rupees|\uD83D\uDCB0 taka|\uD83D\uDCB0 crore|\uD83D\uDCB0 lakh|\uD83D\uDCB0 ",
                "cricket|\uD83C\uDFCF ipl|\uD83C\uDFCF india|\uD83C\uDDEE\uD83C\uDDF3 bharat|\uD83C\uDDEE\uD83C\uDDF3 hindustan|\uD83C\uDDEE\uD83C\uDDF3 ",
                "mubarak|\uD83C\uDF89 badhai|\uD83C\uDF89 shuvo|\uD83C\uDF89 shubho|\uD83C\uDF89 dua|\uD83E\uDD32 ameen|\uD83E\uDD32 inshallah|\uD83E\uDD32 mashallah|\uD83E\uDD32 alhamdulillah|\uD83E\uDD32 salam|\uD83D\uDC4B ",
                "baarish|\uD83C\uDF27\uFE0F barish|\uD83C\uDF27\uFE0F brishti|\uD83C\uDF27\uFE0F subah|\u2600\uFE0F sokal|\u2600\uFE0F raat|\uD83C\uDF19 chaand|\uD83C\uDF19 suraj|\u2600\uFE0F phool|\uD83C\uDF38 ghar|\uD83C\uDFE0 bari|\uD83C\uDFE0 "
        );

        addAllTo(ES_MAP, "amor|\u2764\uFE0F feliz|\uD83D\uDE0A gracias|\uD83D\uDE4F hola|\uD83D\uDC4B fuego|\uD83D\uDD25 cafe|\u2615 fiesta|\uD83C\uDF89 ");
        addAllTo(FR_MAP, "amour|\u2764\uFE0F merci|\uD83D\uDE4F bonjour|\uD83D\uDC4B feu|\uD83D\uDD25 cafe|\u2615 heureux|\uD83D\uDE0A ");
        addAllTo(DE_MAP, "liebe|\u2764\uFE0F danke|\uD83D\uDE4F hallo|\uD83D\uDC4B feuer|\uD83D\uDD25 kaffee|\u2615 bier|\uD83C\uDF7A ");
        addAllTo(PT_MAP, "amor|\u2764\uFE0F obrigado|\uD83D\uDE4F obrigada|\uD83D\uDE4F ola|\uD83D\uDC4B fogo|\uD83D\uDD25 cafe|\u2615 ");
        addAllTo(RU_MAP, "\u043B\u044E\u0431\u043E\u0432\u044C|\u2764\uFE0F \u0441\u043F\u0430\u0441\u0438\u0431\u043E|\uD83D\uDE4F \u043F\u0440\u0438\u0432\u0435\u0442|\uD83D\uDC4B \u043E\u0433\u043E\u043D\u044C|\uD83D\uDD25 \u043A\u043E\u0444\u0435|\u2615 ");
        addAllTo(IT_MAP, "amore|\u2764\uFE0F grazie|\uD83D\uDE4F ciao|\uD83D\uDC4B fuoco|\uD83D\uDD25 caffe|\u2615 pizza|\uD83C\uDF55 ");
        addAllTo(TR_MAP, "ask|\u2764\uFE0F tesekkur|\uD83D\uDE4F merhaba|\uD83D\uDC4B ates|\uD83D\uDD25 kahve|\u2615 cay|\uD83C\uDF75 ");
        addAllTo(ID_MAP, "cinta|\u2764\uFE0F makasih|\uD83D\uDE4F halo|\uD83D\uDC4B api|\uD83D\uDD25 kopi|\u2615 ");
        addAllTo(MS_MAP, "cinta|\u2764\uFE0F makan|\uD83C\uDF7D\uFE0F kopi|\u2615 ");
        addAllTo(PL_MAP, "milosc|\u2764\uFE0F dzieki|\uD83D\uDE4F czesc|\uD83D\uDC4B ogien|\uD83D\uDD25 kawa|\u2615 ");
        addAllTo(NL_MAP, "liefde|\u2764\uFE0F bedankt|\uD83D\uDE4F hallo|\uD83D\uDC4B vuur|\uD83D\uDD25 koffie|\u2615 ");
        addAllTo(UK_MAP, "\u043B\u044E\u0431\u043E\u0432|\u2764\uFE0F \u0434\u044F\u043A\u0443\u044E|\uD83D\uDE4F \u043F\u0440\u0438\u0432\u0456\u0442|\uD83D\uDC4B \u0432\u043E\u0433\u043E\u043D\u044C|\uD83D\uDD25 \u043A\u0430\u0432\u0430|\u2615 ");
        addAllTo(RO_MAP, "iubire|\u2764\uFE0F multumesc|\uD83D\uDE4F salut|\uD83D\uDC4B foc|\uD83D\uDD25 cafea|\u2615 ");
        addAllTo(CS_MAP, "laska|\u2764\uFE0F dekuji|\uD83D\uDE4F ahoj|\uD83D\uDC4B ohen|\uD83D\uDD25 kava|\u2615 ");
        addAllTo(FA_MAP, "\u0639\u0634\u0642|\u2764\uFE0F \u0645\u0645\u0646\u0648\u0646|\uD83D\uDE4F \u0633\u0644\u0627\u0645|\uD83D\uDC4B \u0642\u0647\u0648\u0647|\u2615 ");
        addAllTo(UR_MAP, "\u067E\u06CC\u0627\u0631|\u2764\uFE0F \u0634\u06A9\u0631\u06CC\u06C1|\uD83D\uDE4F \u0686\u0627\u0626\u06D2|\u2615 ");
        addAllTo(FIL_MAP, "mahal|\u2764\uFE0F salamat|\uD83D\uDE4F kumusta|\uD83D\uDC4B kape|\u2615 ");

        // Multi-word trigger phrases inserted directly so single-word whitespace splitting stays exact.
        MAP.put("thank you", "\uD83D\uDE4F");
        MS_MAP.put("terima kasih", "\uD83D\uDE4F");
    }

    private PixelBoardEmojiSuggester() {
    }

    private static void addAllTo(Map<String, String> target, String... groups) {
        if (groups == null) {
            return;
        }
        for (int g = 0; g < groups.length; g++) {
            String group = groups[g];
            if (group == null || group.isEmpty()) {
                continue;
            }
            String[] pairs = group.trim().split("\\s+");
            for (int i = 0; i < pairs.length; i++) {
                String pair = pairs[i];
                int sep = pair.lastIndexOf('|');
                if (sep <= 0 || sep >= pair.length() - 1) {
                    continue;
                }
                String key = fold(pair.substring(0, sep));
                String emoji = pair.substring(sep + 1).trim();
                if (!key.isEmpty() && !emoji.isEmpty()) {
                    target.put(key, emoji);
                }
            }
        }
    }

    /**
     * Suggests an emoji for the given word and language code, or {@code null} if none matches.
     */
    public static String suggestFor(String word, String langCode) {
        if (word == null) {
            return null;
        }
        String k = fold(word);
        if (k.isEmpty()) {
            return null;
        }
        String normalizedLang = langCode == null ? LANG_EN : langCode.trim().toLowerCase(Locale.US);
        if (LANG_ES.equals(normalizedLang)) {
            String e = ES_MAP.get(k);
            if (e != null) return e;
        } else if (LANG_FR.equals(normalizedLang)) {
            String e = FR_MAP.get(k);
            if (e != null) return e;
        } else if (LANG_PT.equals(normalizedLang) || LANG_PT_BR.equals(normalizedLang)) {
            String e = PT_MAP.get(k);
            if (e != null) return e;
        } else if (LANG_RU.equals(normalizedLang)) {
            String e = RU_MAP.get(k);
            if (e != null) return e;
        } else if (LANG_DE.equals(normalizedLang)) {
            String e = DE_MAP.get(k);
            if (e != null) return e;
        } else if (LANG_MS.equals(normalizedLang)) {
            String e = MS_MAP.get(k);
            if (e != null) return e;
        } else if (LANG_PL.equals(normalizedLang)) {
            String e = PL_MAP.get(k);
            if (e != null) return e;
        } else if (LANG_RO.equals(normalizedLang)) {
            String e = RO_MAP.get(k);
            if (e != null) return e;
        } else if (LANG_CS.equals(normalizedLang)) {
            String e = CS_MAP.get(k);
            if (e != null) return e;
        } else if (LANG_UK.equals(normalizedLang)) {
            String e = UK_MAP.get(k);
            if (e != null) return e;
        } else if (LANG_NL.equals(normalizedLang)) {
            String e = NL_MAP.get(k);
            if (e != null) return e;
        } else if (LANG_IT.equals(normalizedLang)) {
            String e = IT_MAP.get(k);
            if (e != null) return e;
        } else if (LANG_FIL.equals(normalizedLang)) {
            String e = FIL_MAP.get(k);
            if (e != null) return e;
        } else if (LANG_TR.equals(normalizedLang)) {
            String e = TR_MAP.get(k);
            if (e != null) return e;
        } else if (LANG_FA.equals(normalizedLang)) {
            String e = FA_MAP.get(k);
            if (e != null) return e;
        } else if (LANG_ID.equals(normalizedLang)) {
            String e = ID_MAP.get(k);
            if (e != null) return e;
        } else if (LANG_UR.equals(normalizedLang)) {
            String e = UR_MAP.get(k);
            if (e != null) return e;
        } else if (LANG_EN_IN.equals(normalizedLang)) {
            String e = EN_IN_MAP.get(k);
            if (e != null) return e;
        }
        return MAP.get(k);
    }

    /**
     * Checks trailing two-word phrase and trailing single word from {@code draftText}
     * (for example {@code "thank you"} or {@code "happy"}) and returns the suggested emoji,
     * or {@code null} when no match exists.
     */
    public static String suggestForDraft(CharSequence draftText, String langCode) {
        if (draftText == null) {
            return null;
        }
        String raw = draftText.toString().trim();
        if (raw.isEmpty()) {
            return null;
        }
        String[] parts = raw.split("\\s+");
        if (parts.length == 0) {
            return null;
        }
        String last = stripTrailingPunctuation(parts[parts.length - 1]);
        if (parts.length >= 2) {
            String prev = stripTrailingPunctuation(parts[parts.length - 2]);
            if (!prev.isEmpty() && !last.isEmpty()) {
                String twoWord = suggestFor(prev + " " + last, langCode);
                if (twoWord != null) {
                    return twoWord;
                }
            }
        }
        return suggestFor(last, langCode);
    }

    private static String stripTrailingPunctuation(String token) {
        if (token == null || token.isEmpty()) {
            return "";
        }
        int end = token.length();
        while (end > 0) {
            char c = token.charAt(end - 1);
            if (c == '.' || c == ',' || c == '!' || c == '?' || c == ':' || c == ';') {
                end--;
            } else {
                break;
            }
        }
        return token.substring(0, end);
    }

    static String fold(String s) {
        if (s == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = Character.toLowerCase(s.charAt(i));
            if (c == '\u0623' || c == '\u0625' || c == '\u0622') c = '\u0627';
            else if (c == '\u0649') c = '\u064A';
            else if (c == '\u0629') c = '\u0647';
            else if (c >= 0x064B && c <= 0x0652) continue;
            else if (c == '\u00E1' || c == '\u00E0' || c == '\u00E2' || c == '\u00E3') c = 'a';
            else if (c == '\u00E9' || c == '\u00E8' || c == '\u00EA' || c == '\u00EB') c = 'e';
            else if (c == '\u00ED' || c == '\u00EE' || c == '\u00EF' || c == '\u00EC') c = 'i';
            else if (c == '\u00F3' || c == '\u00F4' || c == '\u00F5' || c == '\u00F2') c = 'o';
            else if (c == '\u00FA' || c == '\u00FC' || c == '\u00F9' || c == '\u00FB') c = 'u';
            else if (c == '\u00F1') c = 'n';
            else if (c == '\u00E7') c = 'c';
            else if (c == '\u0105') c = 'a';
            else if (c == '\u0107') c = 'c';
            else if (c == '\u0119') c = 'e';
            else if (c == '\u0142') c = 'l';
            else if (c == '\u0144') c = 'n';
            else if (c == '\u015B') c = 's';
            else if (c == '\u017A' || c == '\u017C') c = 'z';
            else if (c == '\u0153') c = 'o';
            else if (c == '\u0451') c = '\u0435';
            else if (c == '\u2019') c = '\'';
            else if (c == 0x093C || c == 0x200C || c == 0x200D) continue;
            else if (c == 0x0901) c = (char) 0x0902;
            sb.append(c);
        }
        return sb.toString().trim();
    }
}
