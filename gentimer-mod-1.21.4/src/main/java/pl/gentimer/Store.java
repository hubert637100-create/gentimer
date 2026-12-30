package pl.gentimer;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.*;
import java.util.*;

public class Store {
    public static class Gen {
        public String server, channel, dim, block;
        public int x, y, z;
        public long duration;   // ms, 0 = jeszcze nieznany
        public long end;        // czas odnowienia (zegar systemowy), 0 = gotowy
        public transient long minedAt; // do pomiaru czasu
    }

    public boolean enabled = true, loop = true;
    public int hudX = 5, hudY = 5;
    public String manualChannel = ""; // pusty = wykrywaj automatycznie
    public List<Gen> gens = new ArrayList<>();

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("gentimer.json");

    static Store load() {
        try {
            if (Files.exists(FILE)) {
                Store s = GSON.fromJson(Files.readString(FILE), Store.class);
                if (s != null) return s;
            }
        } catch (Exception e) {
            System.err.println("[gentimer] Błąd odczytu: " + e);
            try { Files.copy(FILE, FILE.resolveSibling("gentimer.bak"), StandardCopyOption.REPLACE_EXISTING); }
            catch (Exception ignored) {}
        }
        return new Store();
    }

    void save() {
        try { Files.writeString(FILE, GSON.toJson(this)); }
        catch (Exception e) { System.err.println("[gentimer] Błąd zapisu: " + e); }
    }
}
