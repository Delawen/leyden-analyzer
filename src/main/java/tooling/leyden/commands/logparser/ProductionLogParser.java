package tooling.leyden.commands.logparser;

import tooling.leyden.aotcache.*;
import tooling.leyden.commands.CommonParameters;
import tooling.leyden.commands.LoadFileCommand;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ProductionLogParser extends LogParser {

    private final Pattern regexpNMethodLoaded =
            Pattern.compile("(?<id>\\d+) \\(A(?<preload>P)?(?<level>\\d)\\) '(?<method>(.)*)': Loaded nmethod from AOT Code Cache");

    public ProductionLogParser(LoadFileCommand loadFile, String playground) {
        super(loadFile, playground);
    }

    public ProductionLogParser(LoadFileCommand loadFile) {
        this(loadFile, null);
    }

    @Override
    protected void processLine(Line line) {
        if (containsTags(line.tags(), "class", "load")) {
            processClassLoad(line);
        } else if (containsTags(line.tags(), "aot", "codecache")) {
            if (containsTags(line.tags(), "nmethod")) {
                processNmethodLoaded(line);
            } else {
                processCodeCache(line);
            }
        } else if (line.level().equals("warning")) {
            processWarning(line.trimmedMessage());
        } else if (line.level().equals("error")) {
            processError(line.trimmedMessage());
        }
    }

    private void processNmethodLoaded(Line line) {
        // [info][aot,codecache,nmethod] 213 (A2) 'java.lang.Math.floorMod(II)I': Loaded nmethod from AOT Code Cache
        Matcher m = regexpNMethodLoaded.matcher(line.trimmedMessage());
        if (m.matches()) {
            String level = m.group("level");
            String key = m.group("method");
            Boolean preload = m.group("preload") != null;

            CommonParameters params = new CommonParameters();
            params.setTypes(new String[] {"NMethod"});
            key = key.replace("(", "\\(");
            key = key.replace("[", "\\[");
            key = key.replace(")", "\\)");
            var identifier = "\\(" + level + "\\) \\[\\d+\\] " + key;
            params.setNameLike(identifier);
            Information.getMyself().getElements(params).map(NMethodObject.class::cast).forEach(nMethod -> {
                nMethod.setPreloaded(preload);
                nMethod.setMethodLoaded(true);
                nMethod.setLoaded(Element.WhichRun.Training);
                Information.getMyself().updateElement(nMethod);
            });
        }
    }

    private void processWarning(String trimmedMessage) {
        if (trimmedMessage.startsWith("The AOT cache was created by a different")) {
            information.addWarning(null, trimmedMessage, WarningType.CacheLoad);
        } else {
            //Very generic, but at least catch things
            information.getWarnings().add(new Warning(trimmedMessage));
        }
    }

    private void processError(String trimmedMessage) {
        if (trimmedMessage.startsWith("An error has occurred while processing the AOT cache")
                || trimmedMessage.equals("Loading static archive failed.")
                || trimmedMessage.equals("Unable to map shared spaces")) {
            information.addWarning(null, trimmedMessage, WarningType.CacheLoad);
        } else {
            //Very generic, but at least catch things
            information.getWarnings().add(new Warning(trimmedMessage));
        }
    }

    @Override
    String getSource() {
        return "Production log";
    }

    private void processClassLoad(Line line) {
        if (line.message().contains(" source: ")) {
            String className = line.message().substring(0, line.message().indexOf("source: ")).trim();
            Element e;
            if (line.message().indexOf("source: shared objects file") > 0) {
                var params = new CommonParameters();
                params.setName(className);
                params.setTypes(new String[]{"Class"});
                var classes = information.getElements(params, super.getPlayground()).findAny();
                //WARNING: create should be covered by the aot map file
                //we are assuming no aot map file was loaded at this point
                //so we create a basic placeholder
                e = classes.orElseGet(() -> ElementFactory.getOrCreate(className, "Class", null, super.getPlayground()));
                information.incrementStatistic("[LOG] Classes loaded from AOT Cache");
                if (className.contains("$$Lambda/")) {
                    //This is a lambda
                    information.incrementStatistic("[LOG] Lambda Methods loaded from AOT Cache");
                }
                Information.getMyself().addSource(e, getSource());
                information.addAOTCacheElement(e);

            } else {
                // else this wasn't loaded from the aot cache
                e = ElementFactory.getOrCreate(className, "Class", null, super.getPlayground());
                e.addSource(getSource());
                if (className.contains("$$Lambda/")) {
                    information.incrementStatistic("[LOG] Lambda Methods not loaded from AOT Cache");
                }
                information.incrementStatistic("[LOG] Classes not loaded from AOT Cache");
            }
            e.addSource("Loaded during production from "
                    + line.content().substring(line.content().indexOf("source: ")));
            e.setLoaded(Element.WhichRun.Production);
        }
    }

    private void processCodeCache(Line line) {
        if (containsTags(line.tags(), "codecache")) {
            if (containsTags(line.tags(), "init")) {
                if (line.trimmedMessage().startsWith("Loaded ")
                        && line.trimmedMessage().endsWith("AOT code entries from AOT Code Cache")) {
                    //[info ][aot,codecache,init] Loaded 493 AOT code entries from AOT Code Cache
                    information.update(new Statistic("[LOG] [CodeCache] Loaded AOT code entries",
                            line.trimmedMessage().substring(7, line.trimmedMessage().substring(7).indexOf(" ") + 7)));
                } else if (line.trimmedMessage().contains(" total=")) {
                    //[debug][aot,codecache,init]   Adapters:  total=493
                    //[debug][aot,codecache,init]   Shared Blobs: total=0
                    //[debug][aot,codecache,init]   C1 Blobs: total=0
                    //[debug][aot,codecache,init]   C2 Blobs: total=0
                    information.update(new Statistic("[LOG] [CodeCache] Loaded " + line.trimmedMessage().substring(0,
                            line.trimmedMessage().indexOf(":")).trim(),
                            line.trimmedMessage().substring(line.trimmedMessage().indexOf(
                                    "total=") + 6)));
                } else if (line.trimmedMessage().startsWith("AOT code cache size:")) {
                    var tmpstr =  line.trimmedMessage().substring(20).trim();
                    //[debug][aot,codecache,init]   AOT code cache size: 598432 bytes
                    information.update(new Statistic("[LOG] [CodeCache] AOT code cache size",
                            tmpstr.substring(0, tmpstr.indexOf(" ")).trim()));
                }
            }
        }
    }

}
