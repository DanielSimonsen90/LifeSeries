package net.mat0u5.lifeseries.seasons.season.wildlife.wildcards.wildcard.sponsors;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import net.mat0u5.lifeseries.LifeSeries;
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.*;

final class SponsorConfig {
    private static final Gson GSON = new Gson();
    private static final Path ROOT = Path.of("config/lifeseries/wildlife/sponsors");
    // Applied to sponsor files generated before the builder flag existed
    private static final Set<String> DEFAULT_BUILDERS = Set.of(
            "bdoubleo100",
            "geminitay",
            "goodtimeswithscar",
            "grian",
            "ldshadowlady",
            "pearlescentmoon",
            "rendog",
            "smajor1995",
            "zombiecleo"
    );
    record Sponsor(String name, String personality, Boolean builder) {
        boolean isBuilder() { return builder==null ? DEFAULT_BUILDERS.contains(slug()) : builder; }
        String slug() { return Normalizer.normalize(name, Normalizer.Form.NFKC).trim().toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", "-").replaceAll("^-|-$", ""); }
    }
    record Personality(String id, String name, Map<String,Double> preferences) {}
    record Quantity(int min,int max,int cap) {}
    record Reward(String item,List<String> tags,int minimumTier,Integer maximumTier,int minimumLives,Integer maximumLives,Quantity quantity,double weight,List<String> enchantments) {
        static Reward block(String item) {
            return new Reward(item,List.of("building"),1,null,1,null,new Quantity(16,32,64),1,null);
        }
        Reward withItem(String replacement) {
            return new Reward(replacement,tags,minimumTier,maximumTier,minimumLives,maximumLives,quantity,weight,enchantments);
        }
    }
    record Tier(int tier,String name,int minStacks,int maxStacks,double quantityMultiplier,String color) {}
    final List<Sponsor> sponsors;
    final Map<String,Personality> personalities;
    final List<Reward> rewards;
    final List<Tier> tiers;

    private SponsorConfig(List<Sponsor> s,Map<String,Personality> p,List<Reward> r,List<Tier> t) {
        sponsors=s; personalities=p; rewards=r; tiers=t;
    }
    static void ensureDefaults() {
        try {
            Files.createDirectories(ROOT);
            for(String file:List.of("sponsors.json","personalities.json","rewards.json","belief-tiers.json")) {
                Path target=ROOT.resolve(file);
                if(Files.exists(target)) continue;
                try(InputStream in=SponsorConfig.class.getResourceAsStream("/sponsor-games/"+file)) {
                    if(in==null) throw new IOException("Missing default "+file);
                    try { Files.copy(in,target); } catch(FileAlreadyExistsException ignored) {}
                }
            }
        } catch(IOException e) { LifeSeries.LOGGER.error("Sponsor Games defaults could not be created",e); }
    }
    private static <T> List<T> read(String file, TypeToken<List<T>> type) throws IOException {
        try(Reader reader=Files.newBufferedReader(ROOT.resolve(file),StandardCharsets.UTF_8)) {
            List<T> result=GSON.fromJson(reader,type.getType());
            if(result==null) throw new IOException("Expected an array in "+file);
            return result;
        }
    }
    // Older generated files lack maximumTier. Preserve the file and apply the new
    // vanilla equipment defaults at runtime. Explicit maximumTier always wins.
    private static Reward withLegacyCeiling(Reward r) {
        if(r==null || r.item()==null || r.maximumTier()!=null) return r;
        Integer max=null;
        if(r.item().matches("minecraft:(leather_(helmet|chestplate|leggings|boots)|stone_(sword|pickaxe|axe|shovel|hoe))")) max=1;
        else if(r.item().matches("minecraft:iron_(helmet|chestplate|leggings|boots|sword|pickaxe|axe|shovel|hoe)"))
            max=r.enchantments()!=null && !r.enchantments().isEmpty()?4:3;
        if(max==null || max<r.minimumTier()) return r;
        return new Reward(r.item(),r.tags(),r.minimumTier(),max,r.minimumLives(),r.maximumLives(),r.quantity(),r.weight(),r.enchantments());
    }
    static SponsorConfig load() throws IOException {
        ensureDefaults();
        Map<String,Personality> personalities=new LinkedHashMap<>();
        for(Personality p:read("personalities.json",new TypeToken<List<Personality>>(){})) {
            if(p==null || p.id()==null || p.id().isBlank() || p.name()==null || p.preferences()==null ||
                p.preferences().entrySet().stream().anyMatch(e -> e.getKey().isBlank() || e.getValue()==null || !Double.isFinite(e.getValue()) || e.getValue()<=0 || e.getValue()>100) ||
                personalities.putIfAbsent(p.id(),p)!=null) {
                LifeSeries.LOGGER.warn("Skipping invalid/duplicate sponsor personality: {}",p);
            }
        }
        List<Sponsor> sponsors=new ArrayList<>();
        Set<String> slugs=new HashSet<>();
        for(Sponsor s:read("sponsors.json",new TypeToken<List<Sponsor>>(){})) {
            if(s==null || s.name()==null || s.slug().isBlank() || !personalities.containsKey(s.personality()) || !slugs.add(s.slug())) {
                LifeSeries.LOGGER.warn("Skipping invalid/duplicate sponsor: {}",s); continue;
            }
            sponsors.add(s);
        }
        List<Tier> tiers=new ArrayList<>();
        Set<Integer> numbers=new HashSet<>();
        for(Tier t:read("belief-tiers.json",new TypeToken<List<Tier>>(){})) {
            if(t==null || t.tier()<1 || t.name()==null || t.name().isBlank() || t.minStacks()<1 || t.maxStacks()<t.minStacks() ||
                    t.maxStacks()>27 || !Double.isFinite(t.quantityMultiplier()) || t.quantityMultiplier()<=0 || t.quantityMultiplier()>64 ||
                    t.color()==null || !t.color().matches("#[0-9a-fA-F]{6}") || !numbers.add(t.tier())) {
                LifeSeries.LOGGER.warn("Skipping invalid/duplicate sponsor tier: {}",t); continue;
            }
            tiers.add(t);
        }
        tiers.sort(Comparator.comparingInt(Tier::tier));
        List<Reward> rewards=new ArrayList<>();
        for(Reward entry:read("rewards.json",new TypeToken<List<Reward>>(){})) {
            Reward r=withLegacyCeiling(entry);
            Quantity q=r==null?null:r.quantity();
            if(r==null || r.item()==null || !r.item().matches("[a-z0-9_.-]+:[a-z0-9_/.-]+") || r.tags()==null || r.tags().stream().anyMatch(t -> t==null || t.isBlank()) ||
                    r.minimumTier()<1 || (r.maximumTier()!=null && r.maximumTier()<r.minimumTier()) || r.minimumLives()<1 || (r.maximumLives()!=null && r.maximumLives()<r.minimumLives()) ||
                    q==null || q.min()<1 || q.max()<q.min() || q.cap()<q.min() || q.max()>4096 || q.cap()>4096 ||
                    !Double.isFinite(r.weight()) || r.weight()<=0 || r.weight()>1000 ||
                    (r.enchantments()!=null && r.enchantments().stream().anyMatch(e -> e==null || !e.matches("[a-z0-9_.-]+:[a-z0-9_/.-]+")))) {
                LifeSeries.LOGGER.warn("Skipping invalid sponsor reward: {}",r); continue;
            }
            rewards.add(r);
        }
        if(sponsors.isEmpty() || tiers.isEmpty() || rewards.isEmpty()) throw new IOException("Sponsor Games requires at least one valid sponsor, tier and reward");
        return new SponsorConfig(List.copyOf(sponsors),Map.copyOf(personalities),List.copyOf(rewards),List.copyOf(tiers));
    }
}
