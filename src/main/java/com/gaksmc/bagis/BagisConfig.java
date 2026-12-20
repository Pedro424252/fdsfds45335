package com.gaksmc.bagis;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Ayarlar: .minecraft/config/gaksmc-bagis.json
 *
 * "patterns" içindeki her satır bir regex'tir ve (?<name>...) ile (?<amount>...) gruplarını içermelidir.
 * Sunucundaki para mesajı farklıysa buraya yenisini ekle, sonra oyunda /bagis yenile yaz.
 */
public class BagisConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("gaksmc-bagis.json");

    public boolean enabled = true;
    public boolean sound = true;
    /** true: 500.000   false: 500000 */
    public boolean groupDigits = true;
    /** Bu miktarın altındaki paralar için hiç bildirim çıkmaz. */
    public long minAmount = 1;
    /** Gönderen kendi adınsa (para senden çıkıyorsa) bildirim çıkmaz. */
    public boolean ignoreSelf = true;
    /** Seviye eşikleri: sarı, mor, kara delik, maksimum efekt, nükleer. */
    public long[] tiers = {500_000L, 1_000_000L, 2_500_000L, 5_000_000L, 10_000_000L};
    public List<String> patterns = new ArrayList<>(List.of(
            "(?<amount>\\d[\\d.,]*)\\s*\\S*\\s+(?<name>[A-Za-z0-9_]{3,16})\\s+hesab[ıi]ndan\\s+al[ıi]nd[ıi]",
            "(?<name>[A-Za-z0-9_]{3,16})\\s+(?:sana|size)\\s+(?<amount>\\d[\\d.,]*)\\S*\\s+(?:g[öo]nderdi|yolland[ıi]|verdi)"
    ));

    private transient List<Pattern> compiled;

    List<Pattern> compiled() {
        if (compiled == null) {
            List<Pattern> out = new ArrayList<>();
            for (String p : patterns) {
                try {
                    out.add(Pattern.compile(p, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE));
                } catch (PatternSyntaxException e) {
                    System.err.println("[GaksBagis] Hatalı regex atlandı: " + p + " -> " + e.getDescription());
                }
            }
            compiled = out;
        }
        return compiled;
    }

    static BagisConfig load() {
        BagisConfig cfg = null;
        try {
            if (Files.exists(FILE)) {
                cfg = GSON.fromJson(Files.readString(FILE, StandardCharsets.UTF_8), BagisConfig.class);
            }
        } catch (Exception e) {
            System.err.println("[GaksBagis] Ayar dosyası okunamadı, varsayılan kullanılıyor: " + e);
        }
        if (cfg == null) cfg = new BagisConfig();
        if (cfg.tiers == null || cfg.tiers.length < 5) cfg.tiers = new BagisConfig().tiers;
        if (cfg.patterns == null) cfg.patterns = new BagisConfig().patterns;
        cfg.save();
        return cfg;
    }

    void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(this), StandardCharsets.UTF_8);
        } catch (IOException e) {
            System.err.println("[GaksBagis] Ayar dosyası yazılamadı: " + e);
        }
    }
}
