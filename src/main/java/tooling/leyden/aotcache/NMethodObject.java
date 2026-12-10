package tooling.leyden.aotcache;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ManyToOne;

import org.jline.utils.AttributedString;
import org.jline.utils.AttributedStringBuilder;
import org.jline.utils.AttributedStyle;
import tooling.leyden.commands.CommonParameters;

/**
 * This class represents a native compiled method inside the AOT Cache.
 */
@Entity
@DiscriminatorValue("NMethodObject")
public class NMethodObject extends CodeObject {

    @ManyToOne(fetch = FetchType.LAZY)
    private MethodObject method;

    private Integer compilationLevel;

    @ManyToOne(fetch = FetchType.LAZY)
    private CodeObject adapter;

    private boolean methodLoaded = false;
    private boolean preloaded = false;

    public NMethodObject() {
    }

    public NMethodObject(String identifier) {
        super(identifier, "NMethod");
    }

    public MethodObject getMethod() {
        return method;
    }

    public void setMethod(String identifier) {
        // translate method signature

        // primitives like  [I convert to int[]
        // int[] java.math.BigInteger.subtract(int[], int[])
        // java.math.BigInteger.subtract([I[I)[I
        // java.lang.String.checkIndex(II)V

        var parameters = translateParameters(identifier);
        String returnType = translateSymbols(identifier.substring(identifier.lastIndexOf(")") + 1));

        String signature = identifier.substring(0, identifier.indexOf("("));

        // move return type to the front
        // java.math.BigInteger.subtract(Ljava/math/BigInteger;)Ljava/math/BigInteger;
        // java.math.BigInteger java.math.BigInteger.subtract(java.math.BigInteger)
        String methodIdentifier = returnType + " " + signature + "(" + parameters + ")";
        this.method = (MethodObject) ElementFactory.getOrCreate(methodIdentifier, "Method", null, this.getPlayground());
        this.addReference(this.getMethod());

        //Search for the adapter, which should come first on the code cache
        CommonParameters cparameters = new CommonParameters();
        cparameters.setTypes(new String[]{"Adapter"});
        cparameters.setNameLike("(.)* " + this.method.getAdapterSignature() + "$");
        Information.getMyself().getElements(cparameters).findAny()
                .ifPresent(a -> this.setAdapter((CodeObject) a));
        if (this.adapter == null) {
            Information.getMyself().addWarning(this, "This nmethod does not have an adapter.", WarningType.CacheCreation);
        } else {
            addReference(this.adapter);
        }
    }

    protected String translateParameters(String identifier) {

        //First we split by classes. So we know each parameter will have primitives and then, maybe, end on an optional class.
        String[] parameters = identifier.substring(identifier.indexOf("(") + 1, identifier.lastIndexOf(")")).split(";");
        for (int i = 0; i < parameters.length; i++) {
            parameters[i] = translateSymbols(parameters[i]);
        }
        return String.join(", ", parameters);
    }

    String translateSymbols(String symbol) {
        //We will receive something on the form:
        // [CI[ILjava/lang/foreign/MemorySegment;
        // BII
        // First primitives (which may be arrays) and an optional class at the end
        StringBuilder sb = new StringBuilder();

        symbol = symbol.replaceAll("/", ".");
        boolean classEnd = false;
        boolean wasArray = false;
        for (char c : symbol.toCharArray()) {
           if (classEnd) {
               if (c != ';') {
                sb.append(c);
                }
                continue;
            } else if (!wasArray && !sb.isEmpty()) {
                sb.append(", ");
            }

            if (c == '[') {
                wasArray = true;
            } else if (c == 'L'){
                classEnd = true;
            } else {
                sb.append(translateNativeToHuman(c));
                if (wasArray) {
                    sb.append("[]");
                    wasArray = false;
                }
            }

        }

        if (wasArray) {
            sb.append("[]");
        }

        return sb.toString();
    }

    private static String translateNativeToHuman(char c) {
        String symbol;
        switch (c) {
            case 'B' -> symbol = "byte";
            case 'S' -> symbol = "short";
            case 'I' -> symbol = "int";
            case 'J' -> symbol = "long";
            case 'F' -> symbol = "float";
            case 'D' -> symbol = "double";
            case 'Z' -> symbol = "boolean";
            case 'C' -> symbol = "char";
            case 'V' -> symbol = "void";
            default -> {
                symbol = c + "";
            }
        }
        return symbol;
    }


    public Integer getCompilationLevel() {
        return compilationLevel;
    }

    public void setCompilationLevel(Integer compilationLevel) {
        this.compilationLevel = compilationLevel;
    }

    @Override
    public boolean isTrained() {
        return true;
    }

    @Override
    public boolean isTraineable() {
        return true;
    }

    public CodeObject getAdapter() {
        return adapter;
    }

    public void setAdapter(CodeObject adapter) {
        this.adapter = adapter;
        Information.getMyself().updateElement(this);
    }

    public boolean isMethodLoaded() {
        return methodLoaded;
    }

    public void setMethodLoaded(boolean loaded) {
        this.methodLoaded = loaded;
    }

    public boolean isPreloaded() {
        return preloaded;
    }

    public void setPreloaded(boolean preloaded) {
        this.preloaded = preloaded;
    }

    @Override
    public AttributedString getDescription(String leftPadding, Boolean verbose, Boolean tips) {
        AttributedStringBuilder sb = new AttributedStringBuilder();
        sb.append(super.getDescription(leftPadding, verbose, tips));
        if (verbose) {
            sb.append(AttributedString.NEWLINE);
            sb.append(leftPadding).append("This is the compiled code of the method ");
            sb.style(AttributedStyle.DEFAULT.bold().foreground(AttributedStyle.CYAN));
            sb.append(method.getKey());
            sb.style(AttributedStyle.DEFAULT);
            sb.append(".");
        }


        if (this.isMethodLoaded()) {
            sb.append(AttributedString.NEWLINE);
            sb.append(leftPadding).append("It was ");
            if (this.isPreloaded()) {
                sb.append("pre");
            }
            sb.append("loaded from the AOT Cache into memory during a training run.");
        }

        sb.append(AttributedString.NEWLINE);
        sb.append(leftPadding).append("Compilation Level: ");
        sb.style(AttributedStyle.DEFAULT.bold().foreground(AttributedStyle.GREEN));
        sb.append("" + this.getCompilationLevel());
        sb.style(AttributedStyle.DEFAULT);
        sb.append(AttributedString.NEWLINE);

        if (verbose) {
            sb.style(AttributedStyle.DEFAULT.foreground(AttributedStyle.BRIGHT));
            sb.append(leftPadding).append("  ℹ\uFE0F  Higher compilation levels mean a more optimized compilation.");
            sb.append(AttributedString.NEWLINE);
        }
        if (tips) {
            sb.style(AttributedStyle.DEFAULT.foreground(AttributedStyle.YELLOW));
            sb.append(leftPadding).append("  \uD83D\uDCA1  Key methods should aim for compilation 3 or above.");
            sb.append(AttributedString.NEWLINE);
        }
        sb.style(AttributedStyle.DEFAULT);
        if (verbose) {
            if (this.adapter != null) {
                sb.append(leftPadding).append("The adapter used to call this method is ");
                sb.style(AttributedStyle.DEFAULT.bold().foreground(AttributedStyle.CYAN));
                sb.append(this.adapter.getKey());
                sb.style(AttributedStyle.DEFAULT);
            } else {
                sb.append(leftPadding).append("The adapter signature that would be used to call this method is '");
                sb.style(AttributedStyle.DEFAULT.bold().foreground(AttributedStyle.GREEN));
                sb.append(this.getMethod().getAdapterSignature());
                sb.style(AttributedStyle.DEFAULT);
                sb.append(leftPadding).append("'.");
            }
            sb.append(AttributedString.NEWLINE);
        }


        return sb.toAttributedString();
    }

}
