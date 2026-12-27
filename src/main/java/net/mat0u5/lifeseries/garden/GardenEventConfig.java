package net.mat0u5.lifeseries.garden;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.Wildcards;
import net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.superpowers.Superpowers;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

public final class GardenEventConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = Path.of("config", "lifeseries", "garden-event.json");
    public String eventName = "Garden Life";
    public Map<String, Player> players = new LinkedHashMap<>();
    public Boogeyman boogeyman = new Boogeyman();
    public Map<String, Preset> sessions = defaults();

    public static final class Player { public String superpower = "random"; public String snailName = "default"; }
    public static final class Soulmates { public List<List<String>> deniedPairs = new ArrayList<>(); }
    public static final class Boogeyman {
        public List<String> blacklistedPlayers = new ArrayList<>();
        public Map<String, Integer> selectionCounts = new LinkedHashMap<>();
    }
    public static final class Roll {
        public boolean enabled = true;
        public int activationMinute = 20;
        public int curseDurationMinutes = 20;
        public boolean soulbound;
    }
    public static final class Preset {
        public Integer startingLives;
        public double lifeAssignmentMinute = 1.0;
        public Integer minimumLives;
        public Integer maximumLives;
        public String triviaQuestions;
        public Roll boogeyman = new Roll();
        public Soulmates soulmates;
        public List<Phase> wildcards;
        public Finale finale;
    }
    public static final class Finale {
        public boolean automatic = true;
        public int activationMinute = 60;
        public int evacuationMinutes = 10;
        public int minimumSize = 50;
        public int shrinkDurationMinutes = 15;
        public int rerollIntervalMinutes = 5;
        public int curseDurationMinutes = 10;
    }
    public static final class Phase {
        public int minute;
        public List<String> activate = new ArrayList<>();
        Phase(int minute, String... ids) { this.minute = minute; activate.addAll(List.of(ids)); }
    }
    private static Map<String, Preset> defaults() {
        Map<String, Preset> result = new LinkedHashMap<>();
        Preset dl = new Preset(); dl.startingLives = 3; dl.boogeyman.soulbound = true; dl.finale = new Finale(); dl.soulmates = new Soulmates();
        Preset ll = new Preset(); ll.minimumLives = 2; ll.maximumLives = 4; ll.finale = new Finale();
        Preset wl = new Preset(); wl.startingLives = 3; wl.triviaQuestions = "General Trivia"; wl.finale = new Finale(); wl.finale.automatic = false; wl.wildcards = new ArrayList<>();
        wl.wildcards.addAll(List.of(new Phase(0,"sponsor_games"),new Phase(30,"size_shifting","trivia"),new Phase(60,"superpowers"),new Phase(90,"snails")));
        result.put("doublelife",dl); result.put("lastlife",ll); result.put("wildlife",wl); return result;
    }
    public static String normalize(String value) { return value.toLowerCase(Locale.ROOT); }
    private static void require(boolean valid, String message) { if (!valid) throw new IllegalArgumentException(message); }
    private static boolean name(String value) { return value != null && value.matches("[A-Za-z0-9_]{1,16}"); }
    public void validate() {
        require(eventName != null && !eventName.isBlank(), "Missing event name");
        require(players != null && boogeyman != null && sessions != null, "Missing config section");
        Set<String> names = new HashSet<>();
        for (var entry : players.entrySet()) {
            require(name(entry.getKey()) && names.add(normalize(entry.getKey())) && entry.getValue()!=null, "Invalid or duplicate player");
            if(entry.getValue().superpower!=null && !entry.getValue().superpower.equalsIgnoreCase("random")) {
                Superpowers power = Superpowers.valueOf(entry.getValue().superpower.toUpperCase(Locale.ROOT));
                require(power != Superpowers.NULL && Superpowers.getImplemented().contains(power), "Invalid power");
            }
        }
        require(sessions.get("doublelife") != null && sessions.get("doublelife").soulmates != null && sessions.get("doublelife").soulmates.deniedPairs != null && boogeyman.blacklistedPlayers != null && boogeyman.selectionCounts != null, "Missing restrictions or history");
        for (var pair : sessions.get("doublelife").soulmates.deniedPairs)
            require(pair!=null && pair.size()==2 && name(pair.get(0)) && name(pair.get(1)) && !pair.get(0).equalsIgnoreCase(pair.get(1)), "Invalid denied pair");
        for(String n:boogeyman.blacklistedPlayers) require(name(n),"Invalid blacklist entry");
        for(var e:boogeyman.selectionCounts.entrySet()) require(name(e.getKey()) && e.getValue()!=null && e.getValue()>=0,"Invalid selection count");
        for(String id:List.of("doublelife","lastlife","wildlife")) {
            Preset p=sessions.get(id); require(p!=null && p.boogeyman!=null && p.boogeyman.activationMinute>=0 && Double.isFinite(p.lifeAssignmentMinute) && p.lifeAssignmentMinute>=0 && p.boogeyman.curseDurationMinutes>0 && p.finale!=null && (!id.equals("wildlife") || p.wildcards!=null),"Invalid session preset");
            if(id.equals("lastlife")) require(p.minimumLives!=null && p.maximumLives!=null && p.minimumLives>=1 && p.maximumLives>=p.minimumLives,"Invalid life range");
            else require(p.startingLives!=null && p.startingLives>=1,"Invalid starting lives");
            int previous=-1; Set<Wildcards> seen=new HashSet<>();
            for(Phase phase:p.wildcards==null?List.<Phase>of():p.wildcards) {
                require(phase!=null && phase.minute>previous && phase.activate!=null && !phase.activate.isEmpty(),"Invalid wildcard timeline");
                previous=phase.minute;
                for(String s:phase.activate) {
                    Wildcards w=Wildcards.valueOf(s.toUpperCase(Locale.ROOT));
                    require(w!=Wildcards.NULL && w!=Wildcards.EMPTY && w.getInstance()!=null && seen.add(w),"Invalid or duplicate wildcard");
                }
            }
            if(p.finale!=null) require(p.finale.activationMinute>=0 && p.finale.evacuationMinutes>=0 && p.finale.minimumSize>=1 && p.finale.shrinkDurationMinutes>0 && p.finale.rerollIntervalMinutes>0 && p.finale.curseDurationMinutes>0,"Invalid finale");
        }
    }
    public static GardenEventConfig load() throws IOException {
        if(!Files.exists(FILE)) { GardenEventConfig c=new GardenEventConfig(); c.save(); return c; }
        GardenEventConfig c=GSON.fromJson(Files.readString(FILE),GardenEventConfig.class);
        if(c==null) throw new IllegalArgumentException("Empty event config");
        c.validate(); return c;
    }
    public GardenEventConfig copy() { return GSON.fromJson(GSON.toJson(this),GardenEventConfig.class); }
    public String overview() {
        List<String> lines=new ArrayList<>();
        lines.add(eventName+" | "+players.size()+" registered players");
        lines.add("Boogeyman: "+boogeyman.blacklistedPlayers.size()+" excluded, "+boogeyman.selectionCounts.size()+" history entries");
        for(var e:sessions.entrySet()) {
            Preset p=e.getValue();
            lines.add(e.getKey()+": "+(p.startingLives!=null?p.startingLives:p.minimumLives+"-"+p.maximumLives)+" lives; boogeyman "+(p.boogeyman.enabled?p.boogeyman.activationMinute+"m":"off")+"; finale "+(p.finale.automatic?p.finale.activationMinute+"m":"manual"));
        }
        lines.add("Details: config info players | boogeyman | doublelife | lastlife | wildlife");
        return String.join("\n",lines);
    }
    public String details(String section) {
        if(section.equals("players")) return GSON.toJson(players);
        if(section.equals("boogeyman")) return GSON.toJson(boogeyman);
        if(sessions.containsKey(section)) return GSON.toJson(sessions.get(section));
        throw new IllegalArgumentException("Unknown config section");
    }
    public static String changes(GardenEventConfig before,GardenEventConfig after) {
        if(before==null) return "Configuration loaded.";
        List<String> lines=new ArrayList<>();
        diff("",GSON.toJsonTree(before),GSON.toJsonTree(after),lines);
        return lines.isEmpty()?"No configuration changes.":"Configuration changes:\n"+String.join("\n",lines);
    }
    private static void diff(String path,com.google.gson.JsonElement before,com.google.gson.JsonElement after,List<String> lines) {
        if(Objects.equals(before,after)) return;
        if(before!=null && after!=null && before.isJsonObject() && after.isJsonObject()) {
            Set<String> keys=new LinkedHashSet<>(before.getAsJsonObject().keySet());
            keys.addAll(after.getAsJsonObject().keySet());
            for(String key:keys) diff(path.isEmpty()?key:path+"."+key,before.getAsJsonObject().get(key),after.getAsJsonObject().get(key),lines);
        } else if(before!=null && after!=null && before.isJsonArray() && after.isJsonArray() && before.getAsJsonArray().size()==after.getAsJsonArray().size()) {
            for(int i=0;i<before.getAsJsonArray().size();i++) diff(path+"["+i+"]",before.getAsJsonArray().get(i),after.getAsJsonArray().get(i),lines);
        } else {
            lines.add(path+": "+(before==null?"(new)":before.toString())+" -> "+(after==null?"(removed)":after.toString()));
        }
    }
    public void save() throws IOException {
        validate(); Files.createDirectories(FILE.getParent());
        Path tmp=Files.createTempFile(FILE.getParent(),"garden-event-",".tmp");
        try {
            Files.writeString(tmp,GSON.toJson(this));
            try { Files.move(tmp,FILE,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING); }
            catch(AtomicMoveNotSupportedException e) { Files.move(tmp,FILE,StandardCopyOption.REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(tmp); }
    }
    public Player player(String name) {
        return players.entrySet().stream().filter(e->e.getKey().equalsIgnoreCase(name)).map(Map.Entry::getValue).findFirst().orElse(null);
    }
}
