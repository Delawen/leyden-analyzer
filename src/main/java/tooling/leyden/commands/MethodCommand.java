package tooling.leyden.commands;

import picocli.CommandLine;
import picocli.CommandLine.Command;
import tooling.leyden.aotcache.*;

import java.util.Comparator;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

@Command(name = "method", mixinStandardHelpOptions = true, version = "1.0", description = {
        "Actions to discover information related to methods." }, subcommands = {
                CommandLine.HelpCommand.class })
class MethodCommand extends BaseCommand {

    @CommandLine.ParentCommand
    DefaultCommand parent;

    @CommandLine.Mixin
    protected CommonParameters parameters;

    @CommandLine.Option(names = { "--tier" }, description = {
            "Filter methods by compilation tier." }, arity = "0..*", paramLabel = "<0..4>")
    protected Integer tier;

    @CommandLine.Option(names = { "--trainingtier" }, description = {
            "Filter methods by training tier." }, arity = "0..*", paramLabel = "<0..4>")
    protected Integer trainingTier;

    @CommandLine.Option(names = { "--compiled" },
            description = {"Filter methods that has been compiled (true) or not compiled (false)" },
            negatable = true,
            arity = "0..1", paramLabel = "<true>")
    protected Boolean hasBeenCompiled;

    @Command(mixinStandardHelpOptions = true, version = "1.0", subcommands = { CommandLine.HelpCommand.class }, description = {
            "List methods available on the cache." })
    public void ls() {
        final var counter = new AtomicInteger();
        var methods = findMethods(counter, parameters, tier, trainingTier, hasBeenCompiled,
                Information.getMyself().getPlaygroundObject());
        final var elements = methods.iterator();
        while (isRunning() && elements.hasNext()) {
            elements.next().toAttributedString().println(parent.getTerminal());
        }
        parent.getOut().println("Found " + counter.get() + " elements.");
    }

    protected Stream<MethodObject> findMethods(AtomicInteger counter, CommonParameters parameters,
                                               Integer tier, Integer trainingTier, Boolean hasBeenCompiled,
                                               Playground playground) {
        return Information.getMyself().findMethods(counter, parameters, tier, trainingTier, hasBeenCompiled, playground);
    }

    @Override
    public void execution() {
        ls();
    }
}
