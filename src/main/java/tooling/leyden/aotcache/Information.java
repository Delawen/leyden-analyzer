package tooling.leyden.aotcache;

import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

import io.quarkus.arc.Arc;

import io.quarkus.arc.Unremovable;
import jakarta.inject.Singleton;
import org.jspecify.annotations.NonNull;
import tooling.leyden.commands.CommonParameters;

@Singleton
@Unremovable
public class Information {

    private Playground currentPlayground = null;

    private ElementRepository elementRepository;
    private PlaygroundRepository playgroundRepository;
    private ConfigurationRepository configurationRepository;
    private StatisticRepository statisticRepository;

    //List of warnings and incidents that may be useful to check
    private final List<Warning> warnings = Collections.synchronizedList(new ArrayList<>());
    private final List<Warning> autoWarnings = Collections.synchronizedList(new ArrayList<>());

    //To find Heap Roots
    private final Set<String> heapRootAddresses = Collections.synchronizedSet(new HashSet<>());
    private ReferencingElement heapRoot = null;

    private final ExecutorService executorService = Executors.newVirtualThreadPerTaskExecutor();

    public static Information getMyself() {
        var container = Arc.container();
        if (container == null) return null;
        var instance = container.instance(Information.class);
        return instance.isAvailable() ? instance.get() : null;
    }

    public Information() {
        io.quarkus.narayana.jta.QuarkusTransaction.requiringNew().run(() -> changePlayground("default"));
    }

    private ElementRepository elementRepository() {
        if (elementRepository == null) {
            elementRepository = lookupRepository(ElementRepository.class);
        }
        return elementRepository;
    }

    public Element updateElement(Element e) {
        if (e == null){
            return e;
        }

        if (e.getPlayground() == null) {
            e.setPlayground(Information.getMyself().getPlaygroundObject());
        }

        if (e.getDbId() == null) {
            elementRepository().getEntityManager().persist(e);
        } else {
            e = elementRepository().getEntityManager().merge(e);
        }

        return e;
    }

    private ConfigurationRepository configurationRepository() {
        if (configurationRepository == null) {
            configurationRepository = lookupRepository(ConfigurationRepository.class);
        }
        return configurationRepository;
    }

    private PlaygroundRepository playgroundRepository() {
        if (playgroundRepository == null) {
            playgroundRepository = lookupRepository(PlaygroundRepository.class);
        }
        return playgroundRepository;
    }

    private StatisticRepository statisticRepository() {
        if (statisticRepository == null) {
            statisticRepository = lookupRepository(StatisticRepository.class);
        }
        return statisticRepository;
    }

    private static <T> T lookupRepository(Class<T> type) {
        var container = Arc.container();
        if (container == null) return null;
        var instance = container.instance(type);
        return instance.isAvailable() ? instance.get() : null;
    }

    public List<Configuration> getConfiguration() {
        return configurationRepository().findAll().list();
    }
    public Configuration getConfiguration(String key, String defaultValue) {
        return configurationRepository().findByName(key)
                .orElseGet(() -> new Configuration(key, defaultValue, getPlaygroundObject()));
    }

    public void update(Configuration config) {
        if (config.getPlayground() == null) {
            config.setPlayground(getPlaygroundObject());
        }
        configurationRepository().getEntityManager().merge(config);
    }

    public void update(Statistic stat) {
        if (stat.getPlayground() == null) {
            stat.setPlayground(getPlaygroundObject());
        }
        configurationRepository().getEntityManager().merge(stat);
    }

    public void incrementStatistic(String key) {
        statisticRepository().incrementStatistic(key);
    }

    public synchronized Statistic getStatistic(String key, Integer defaultValue) {
        statisticRepository().createStatistic(key, defaultValue);
        return statisticRepository().findByName(key).get();
    }

    public List<Statistic> getStatistic() {
        return statisticRepository().findAll().list();
    }

    public void addAOTCacheElement(Element e) {
        e.setInCache(true);

        // Due to ordering in logfiles, sometimes an asset gets
        // referenced before the asset itself gets defined.
        if (heapRootAddresses.contains(e.getAddress())) {
            e.setHeapRoot(true);
            heapRootAddresses.remove(e.getAddress());
            if (heapRoot != null) {
                heapRoot.addReference(e);
            }
        }

        updateElement(e);
    }

    public void addHeapRoot(String address) {
        this.heapRootAddresses.add(address);
    }

    public boolean isHeapRootSet() {
        return this.heapRoot != null;
    }

    public void setHeapRoot(ReferencingElement e) {
        this.heapRoot = e;
    }

    public void addWarning(Element element, String reason, WarningType warningType) {
        this.warnings.add(new Warning(element, reason, warningType));
    }

    public void clearHeapRoots() {
        heapRootAddresses.clear();
        heapRoot = null;
    }

    public void clear(String playground_name) {

        io.quarkus.narayana.jta.QuarkusTransaction.joiningExisting().run(() -> {
            var playground = Information.getMyself().playgroundRepository().find("identifier", playground_name).firstResultOptional();
            if (playground.isPresent()) {
                elementRepository().deleteAll(playground.get());
                configurationRepository().deleteAll(playground.get());
                statisticRepository().deleteAll(playground.get());
                playgroundRepository().deleteById(playground.get().getDbId());
            }
            warnings.removeIf(w -> w.isInPlayground(playground_name));
            autoWarnings.removeIf(w -> w.isInPlayground(playground_name));
            if (playground_name.equalsIgnoreCase(this.getPlayground())) {
                changePlayground("default");
            }
        });
    }

    public void clear() {

        io.quarkus.narayana.jta.QuarkusTransaction.requiringNew().run(() -> {
            elementRepository().deleteAll();
            configurationRepository().deleteAll();
            statisticRepository().deleteAll();
            playgroundRepository().deleteAll();
            changePlayground("default");

            warnings.clear();
            autoWarnings.clear();
        });
    }

    public boolean cacheContains(Element e) {
        CommonParameters parameters = new CommonParameters();
        parameters.setName(e.getKey());
        parameters.setTypes(new String[]{e.getType()});
        parameters.setUse(CommonParameters.ElementsToUse.cached);
        return getElements(parameters).findAny().isPresent();
    }

    public Element getByAddress(String address, Playground playground) {
        return elementRepository().findByAddress(address, playground).orElse(null);
    }

    public Element getByDbId(Long dbId) {
        return elementRepository().findByDbId(dbId).orElse(null);
    }

    public Future<Stream<Element>> getFutureElements(CommonParameters parameters) {
        return executorService.submit(() -> {
            AtomicReference<Stream<Element>> res = new AtomicReference<>();
            io.quarkus.narayana.jta.QuarkusTransaction.requiringNew().run(() -> res.set(getElements(parameters)));
            return res.get();
        });
    }
    public Future<Long> getFutureCount(CommonParameters parameters, Playground playground) {
        return executorService.submit(() -> {
            AtomicReference<Long> res = new AtomicReference<>();
            io.quarkus.narayana.jta.QuarkusTransaction.requiringNew()
                    .run(() -> res.set(countElements(parameters, playground)));
            return res.get();
        });
    }

    public Stream<Element> getElements(CommonParameters parameters) {
        return getElements(parameters, Information.getMyself().getPlaygroundObject());
    }

    public Stream<Element> getElements(CommonParameters parameters, Playground playground) {
        return elementRepository().findByParameters(parameters, playground).stream();
    }

    public Long countElements(CommonParameters parameters, Playground playground) {
        return elementRepository().countByParameters(parameters, playground);
    }

    public static Stream<Element> filterByParams(String[] packageName,
                                                 String[] excludePackageName,
                                                 String[] types,
                                                 Stream<Element> result) {
        CommonParameters parameters = new CommonParameters();
        parameters.setPackageName(packageName);
        parameters.setExcludePackageName(excludePackageName);
        parameters.setTypes(types);

        return filterByParams(parameters, result);
    }

    public static Stream<Element> filterByParams(CommonParameters parameters, Stream<Element> result) {
        var packageName = parameters.getPackageName();
        var excludePackageName = parameters.getExcludePackageName();

        if (packageName != null && packageName.length > 0) {
            result = result.filter(e -> {
                if (e instanceof ClassObject classObject) {
                    return Arrays.stream(packageName).anyMatch(p -> classObject.getPackageName().startsWith(p));
                }
                if (e instanceof MethodObject methodObject) {
                    if (methodObject.getClassObject() != null) {
                        return Arrays.stream(packageName)
                                .anyMatch(p -> methodObject.getClassObject().getPackageName().startsWith(p));
                    }
                    return Arrays.stream(packageName).anyMatch(p -> methodObject.getName().startsWith(p));
                }
                if (e.getType().equals("Object")
                        || e.getType().startsWith("ConstantPool")) {
                    return Arrays.stream(packageName)
                            .anyMatch(p -> e.getKey().startsWith(p));
                }
                if (e.getType().endsWith("TrainingData")
                        || e.getType().equalsIgnoreCase("MethodData")
                        || e.getType().equalsIgnoreCase("MethodCounters")) {
                    return Arrays.stream(packageName)
                            .anyMatch(p -> ((ReferencingElement) e).getReferences().stream()
                                    .anyMatch(r -> {
                                        if (r instanceof ClassObject classObject) {
                                            return classObject.getPackageName().startsWith(p);
                                        } else if (r instanceof MethodObject methodObject) {
                                            return methodObject.getClassObject().getPackageName().startsWith(p);
                                        }
                                        return false;
                                    }));
                }
                return false;
            });
        }

        if (excludePackageName != null && excludePackageName.length > 0) {
            result = result.filter(e -> {
                if (e instanceof ClassObject classObject) {
                    return Arrays.stream(excludePackageName).noneMatch(p -> classObject.getPackageName().startsWith(p));
                }
                if (e instanceof MethodObject methodObject) {
                    if (methodObject.getClassObject() != null) {
                        return Arrays.stream(excludePackageName)
                                .noneMatch(p -> methodObject.getClassObject().getPackageName().startsWith(p));
                    }
                    return Arrays.stream(excludePackageName).noneMatch(p -> methodObject.getName().startsWith(p));
                }
                if (e.getType().equals("Object") || e.getType().startsWith("ConstantPool")) {
                    return Arrays.stream(excludePackageName).noneMatch(p -> e.getKey().startsWith(p));
                }
                if (e.getType().endsWith("TrainingData")
                        || e.getType().equalsIgnoreCase("MethodData")
                        || e.getType().equalsIgnoreCase("MethodCounters")) {
                    return Arrays.stream(excludePackageName)
                            .noneMatch(p -> ((ReferencingElement) e).getReferences().stream()
                                    .anyMatch(r -> {
                                        if (r instanceof ClassObject classObject) {
                                            return classObject.getPackageName().startsWith(p);
                                        } else if (r instanceof MethodObject methodObject) {
                                            return methodObject.getClassObject().getPackageName().startsWith(p);
                                        }
                                        return false;
                                    }));
                }
                return false;
            });
        }

        if (parameters.getTypes() != null && parameters.getTypes().length > 0) {
            result = result.filter(
                    e -> Arrays.stream(parameters.getTypes())
                            .anyMatch(t -> t.equalsIgnoreCase(e.getType())));
        }

        if (parameters.getShowAOTInited() != null) {
            result = result.filter(e -> {
                if (e instanceof InstanceObject io) {
                    return io.isAOTinited() == parameters.getShowAOTInited();
                } else {
                    return true;
                }
            });
        }

        if (parameters.getTrained() != null) {
            if (parameters.getTrained()) {
                result = result.filter(e -> e.isTraineable() && e.isTrained());
            } else {
                result = result.filter(e -> e.isTraineable() && !e.isTrained());
            }
        }

        if (!parameters.getLambdas()) {
            result = result.filter(e -> {
                if (e instanceof ClassObject classObject) {
                    return !classObject.getName().contains("$$Lambda");
                } else {
                    return true;
                }
            });
        }

        if (!parameters.getInnerClasses()) {
            result = result.filter(e -> {
                if (e instanceof ClassObject classObject) {
                    return !classObject.getName().contains("$");
                } else {
                    return true;
                }
            });
        }

        if (parameters.getReferencing() != null) {
            result = result.filter(e -> {
                if (e instanceof ReferencingElement re) {
                    return re.getReferences().stream().anyMatch(
                            ref -> ref.getKey().equalsIgnoreCase(parameters.getReferencing()));
                }
                return false;
            });
        }

        if (parameters.getInstanceOf() != null) {
            result = result.filter(e -> {
                if (e instanceof InstanceObject io) {
                    return io.getInstanceOf() != null &&
                            io.getInstanceOf().getKey().equalsIgnoreCase(parameters.getInstanceOf());
                }
                return false;
            });
        }

        switch (parameters.getLoaded()) {
            case training -> result = result.filter(e -> e.getType().equalsIgnoreCase("Class")
                    && e.wasLoaded().equals(Element.WhichRun.Training)
                    && !((ClassObject) e).isArray());
            case production -> result = result.filter(e -> e.getType().equalsIgnoreCase("Class") &&
                    e.wasLoaded().equals(Element.WhichRun.Production));
            case both -> result = result.filter(e -> e.getType().equalsIgnoreCase("Class") &&
                    e.wasLoaded().equals(Element.WhichRun.Both));
            case none -> result = result.filter(e -> e.getType().equalsIgnoreCase("Class") &&
                    e.wasLoaded().equals(Element.WhichRun.None));
            default -> {
            }
        }

        return result;
    }

    public List<Warning> getWarnings() {
        return warnings;
    }

    public List<Warning> getAutoWarnings() {
        return autoWarnings;
    }

    public Collection<Element> getAll() {
        return elementRepository().findAllCached(getPlaygroundObject());
    }

    public List<String> getAllTypes() {
        AtomicReference<List<String>> res = new AtomicReference<>();
        io.quarkus.narayana.jta.QuarkusTransaction.joiningExisting().run(() -> res.set(elementRepository().findAllTypes()));
        return res.get();
    }

    public List<String> getAllPackages() {
        AtomicReference<List<String>> res = new AtomicReference<>();
        io.quarkus.narayana.jta.QuarkusTransaction.joiningExisting().run(() -> res.set(elementRepository().findAllPackages()));
        return res.get();
    }

    public Collection<String> getIdentifiers() {

        AtomicReference<List<String>> res = new AtomicReference<>();
        io.quarkus.narayana.jta.QuarkusTransaction.joiningExisting().run(() -> res.set(elementRepository().findAllClassIdentifiers()));
        return res.get();
    }

    public List<String> getAddressess() {
        return elementRepository().findHeapRootAddresses();
    }

    public Collection<Element> getWhoReferencesMe(Element element) {
        return elementRepository().findWhoReferencesMe(element);
    }

    public long getCount() {
        return elementRepository().count(
                "SELECT e FROM Element e WHERE playground = :playground",
                Map.of("playground", currentPlayground));
    }

    public long getPackagesCount() {
        return elementRepository().count(
                "SELECT DISTINCT e.packageName FROM Element e WHERE playground = :playground",
                Map.of("playground", currentPlayground));
    }

    public long getTypesCount() {
        return elementRepository().count(
                "SELECT DISTINCT e.type FROM Element e WHERE playground = :playground",
                Map.of("playground", currentPlayground));
    }

    public Map<String, Long> getDetailedCount(Playground playground) {
        var res = new HashMap<String, Long>();
        var list = elementRepository().getEntityManager()
                .createQuery("SELECT e.type, Count(*) as count FROM Element e "
                        + " WHERE playground = :playground "
                        + "GROUP BY type")
                .setParameter("playground", playground)
                .getResultList();
        for (Object o : list) {
            var data = (Object[]) o;
            res.put((String) data[0], (Long) data[1]);
        }
        return res;
    }

    //Use it only on tests if needed
    public void flush() {
        io.quarkus.narayana.jta.QuarkusTransaction.joiningExisting()
                .run(() ->elementRepository().getEntityManager().flush());
    }

    public Element refresh(Element re) {
        return elementRepository().findById(re.getDbId());
    }

    public Playground refresh(Playground p) {
        if (p != null && p.getDbId() == null) {
            playgroundRepository().persist(p);
        } else if (p != null) {
            p = playgroundRepository().findById(p.getDbId());
        }

        return p;
    }

    public void addRelationship(ReferencingElement ref, Element e) {
        if (ref == null || e == null || ref.equals(e)) {
            return;
        }
        if (ref.getDbId() == null) {
            ref = (ReferencingElement) updateElement(ref);
        }
        if (e.getDbId() == null) {
            e = updateElement(e);
        }
        elementRepository().addRelationship(ref.getDbId(), e.getDbId());
    }
    public void addSource(Element e, String source) {
        if (source == null || e == null) {
            return;
        }
        if (e.getDbId() == null) {
            e = updateElement(e);
        }
        elementRepository().addSource(e.getDbId(), source);
    }

    public void replacePlaceHolders(Playground playground) {
        elementRepository().replacePlaceHolders(playground);
    }

    public PlaceHolderElement getPlaceholder(String address, Playground playground) {
        return elementRepository().getPlaceholder(address, playground).orElse(null);
    }

    public void replacePlaceHolder(PlaceHolderElement placeholder, Element asset) {
        elementRepository().replacePlaceHolder(placeholder, asset);
    }

    public String getPlayground() {
        return this.currentPlayground.getIdentifier();
    }
    
    public Playground getPlayground(String identifier) {
        return this.playgroundRepository().findByIdentifier(identifier).orElse(null);
    }
    public List<String> getPlaygrounds() {
        return this.playgroundRepository().findAll().stream().map(p -> p.getIdentifier()).toList();
    }

    public Playground getPlaygroundObject() {
        io.quarkus.narayana.jta.QuarkusTransaction.joiningExisting().run(
                () -> this.currentPlayground = refresh(this.currentPlayground));
        return this.currentPlayground;
    }

    public void changePlayground(String identifier) {
        io.quarkus.narayana.jta.QuarkusTransaction.joiningExisting().run(() -> {
            this.currentPlayground = getOrCreatePlayground(identifier);
        });
    }

    public Playground getOrCreatePlayground(String identifier) {
        AtomicReference<Playground> result = new AtomicReference<>();
        io.quarkus.narayana.jta.QuarkusTransaction.joiningExisting().run(() -> {
            result.set(this.playgroundRepository().findByIdentifier(identifier).orElseGet(() -> {
                var p = new Playground();
                p.setIdentifier(identifier);
                playgroundRepository().getEntityManager().persist(p);
                return p;
            }));
        });
        return result.get();
    }

    public @NonNull Map<Integer, Long> getCompiledLevels(Playground playground) {
        return elementRepository().getCompiledLevels(playground);
    }

    public @NonNull Map<Integer, Long> getCompiledTrainingLevelsForCachedMethods() {
        return elementRepository().getCachedCompileTrainingLevels();
    }

    public List<MethodObject> getMethods(Boolean hasNMethods, Element.WhichRun whichRun, ClassObject classObject, CommonParameters.ElementsToUse elementsToUse) {
        return elementRepository().getMethods(hasNMethods, whichRun, classObject, elementsToUse);
    }

    public Long getMethodsCount(Boolean hasNMethods, Element.WhichRun whichRun, ClassObject classObject, CommonParameters.ElementsToUse elementsToUse) {
        return elementRepository().getMethodsCount(hasNMethods, whichRun, classObject, elementsToUse);
    }

    public Stream<MethodObject> findMethods(AtomicInteger counter, CommonParameters parameters,
                                            Integer tier, Integer trainingTier, Boolean hasBeenCompiled,
                                            Playground playground) {
        return elementRepository().findMethods(counter, parameters, tier, trainingTier, hasBeenCompiled, playground);
    }

    public Long getMethodsCount(CommonParameters parameters,
                                            Integer tier, Integer trainingTier, Boolean hasBeenCompiled,
                                            Playground playground) {

        return elementRepository().getMethodsCount(parameters, tier, trainingTier, hasBeenCompiled, playground);
    }


}
