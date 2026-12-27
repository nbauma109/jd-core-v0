package jd.core.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;

import org.jd.core.v1.api.loader.Loader;
import org.jd.core.v1.util.ZipLoader;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * Verifies decompiler fixes added for Apache Commons Collections 4.6.0 and
 * exercises the defensive branches introduced during PR #559 review.
 */
public class CommonsCollections4DecompilationTest extends AbstractTestCase {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    @Override
    protected boolean showLineNumbers() {
        return false;
    }

    @Override
    protected boolean recompile() {
        return false;
    }

    private Loader collections4Loader() throws IOException {
        URL location = org.apache.commons.collections4.CollectionUtils.class
                .getProtectionDomain().getCodeSource().getLocation();
        try (InputStream in = location.openStream()) {
            return new CompositeLoader(in);
        }
    }

    @Test
    public void testCollections4DecompilationShapes() throws IOException {
        Loader loader = collections4Loader();

        String bitMapExtractor = decompile("org/apache/commons/collections4/bloomfilter/BitMapExtractor", loader);
        assertTrue(bitMapExtractor, bitMapExtractor.contains("final class Bits"));
        assertTrue(bitMapExtractor, bitMapExtractor.contains("Bits bits = new Bits()"));

        String indexExtractor = decompile("org/apache/commons/collections4/bloomfilter/IndexExtractor", loader);
        assertTrue(indexExtractor, indexExtractor.contains("final class Indices"));
        assertTrue(indexExtractor, indexExtractor.contains("Indices indices = new Indices()"));

        String enhancedDoubleHasher = decompile("org/apache/commons/collections4/bloomfilter/EnhancedDoubleHasher", loader);
        assertTrue(enhancedDoubleHasher, enhancedDoubleHasher.contains("(long)(byteArray[i] & 0xFF) << shift"));

        String abstractMapMultiSet = decompile("org/apache/commons/collections4/multiset/AbstractMapMultiSet", loader);
        assertTrue(abstractMapMultiSet, abstractMapMultiSet.contains("this.parent.size -= count;"));
        assertFalse(abstractMapMultiSet, abstractMapMultiSet.contains("this.parent.size = count;"));

        String fixedOrderComparator = decompile("org/apache/commons/collections4/comparators/FixedOrderComparator", loader);
        assertFalse(fixedOrderComparator, fixedOrderComparator.contains("/* Error */"));

        String permutationIterator = decompile("org/apache/commons/collections4/iterators/PermutationIterator", loader);
        assertTrue(permutationIterator, permutationIterator.contains("this.keys[i] <= largestKey"));

        String abstractMultiValuedMap = decompile("org/apache/commons/collections4/multimap/AbstractMultiValuedMap", loader);
        // 'MultiSet.Entry' is referenced too: 'Entry' alone would be ambiguous
        assertTrue(abstractMultiValuedMap, abstractMultiValuedMap.contains("extends AbstractSet<Map.Entry<K, Collection<V>>>"));
        java.nio.file.Path source = tmp.newFolder().toPath().resolve("AbstractMultiValuedMap.java");
        java.nio.file.Files.writeString(source, abstractMultiValuedMap);
        assertEquals(abstractMultiValuedMap, 0, javax.tools.ToolProvider.getSystemJavaCompiler().run(null, null, null,
                "-proc:none", "-classpath", System.getProperty("java.class.path"),
                "-d", source.getParent().toString(), source.toString()));
        assertTrue(abstractMultiValuedMap, abstractMultiValuedMap.contains("(T[])CollectionUtils.EMPTY_COLLECTION.toArray(a)"));
        assertTrue(abstractMultiValuedMap, abstractMultiValuedMap.contains("(Iterable<V>)"));

        String iteratorChain = decompile("org/apache/commons/collections4/iterators/IteratorChain", loader);
        assertTrue(iteratorChain, iteratorChain.contains("(Iterable<Iterator<? extends E>>)"));

        String defaultedMap = decompile("org/apache/commons/collections4/map/DefaultedMap", loader);
        assertTrue(defaultedMap, defaultedMap.contains("this.value.apply((K)key)"));

        String multiValueMap = decompile("org/apache/commons/collections4/map/MultiValueMap", loader);
        assertTrue(multiValueMap, multiValueMap.contains("(Class)ArrayList.class"));
        assertTrue(multiValueMap, multiValueMap.contains("(Iterable<Entry<? extends K, Object>>)"));
        assertTrue(multiValueMap, multiValueMap.contains("(Collection<Object>)(this.valuesView = new Values())"));
        assertTrue(multiValueMap, multiValueMap.contains("coll.add((V)value)"));

        String mapUtils = decompile("org/apache/commons/collections4/MapUtils", loader);
        assertTrue(mapUtils, mapUtils.contains("map.put((K)sub[0], (V)sub[1])"));

        String abstractLinkedList = decompile("org/apache/commons/collections4/list/AbstractLinkedList", loader);
        assertTrue(abstractLinkedList, abstractLinkedList.contains("array[i] = (T)node.getValue()"));

        String iteratorOperations = decompile("org/apache/commons/collections4/iterators/IteratorOperations", loader);
        assertTrue(iteratorOperations, iteratorOperations.contains("return addTo(collectionSupplier.get())"));

        String multiKey = decompile("org/apache/commons/collections4/keyvalue/MultiKey", loader);
        assertTrue(multiKey, multiKey.contains("(K[])("));

        // Decompile additional commons-collections4 classes exercising cast, wildcard,
        // inner-class, and accessor branches across the diff.
        String[] extraClasses = {
                "org/apache/commons/collections4/CollectionUtils",
                "org/apache/commons/collections4/FluentIterable",
                "org/apache/commons/collections4/ListUtils",
                "org/apache/commons/collections4/SetUtils",
                "org/apache/commons/collections4/PredicateUtils",
                "org/apache/commons/collections4/TransformerUtils",
                "org/apache/commons/collections4/ClosureUtils",
                "org/apache/commons/collections4/FactoryUtils",
                "org/apache/commons/collections4/IteratorUtils",
                "org/apache/commons/collections4/QueueUtils",
                "org/apache/commons/collections4/bag/AbstractMapBag",
                "org/apache/commons/collections4/bidimap/AbstractDualBidiMap",
                "org/apache/commons/collections4/bidimap/TreeBidiMap",
                "org/apache/commons/collections4/bloomfilter/LayerManager",
                "org/apache/commons/collections4/collection/IndexedCollection",
                "org/apache/commons/collections4/map/AbstractHashedMap",
                "org/apache/commons/collections4/map/AbstractReferenceMap",
                "org/apache/commons/collections4/map/CompositeMap",
                "org/apache/commons/collections4/map/LazyMap",
                "org/apache/commons/collections4/map/MultiKeyMap",
                "org/apache/commons/collections4/map/StaticBucketMap",
                "org/apache/commons/collections4/multimap/ArrayListValuedHashMap",
                "org/apache/commons/collections4/multimap/HashSetValuedHashMap",
                "org/apache/commons/collections4/multiset/AbstractMultiSet",
                "org/apache/commons/collections4/trie/AbstractPatriciaTrie"
        };
        for (String cls : extraClasses) {
            String src = decompile(cls, loader);
            assertFalse(cls, src.isEmpty());
        }
    }

    @Test
    public void testPutFieldAccessorAndLocalVariablesHelpers() {
        jd.core.model.classfile.accessor.PutFieldAccessor plain =
                new jd.core.model.classfile.accessor.PutFieldAccessor(
                        jd.core.model.classfile.accessor.AccessorConstants.ACCESSOR_PUTFIELD,
                        "a/B", "f", "I");
        assertNull(plain.operator());
        assertEquals("f", plain.fieldName());

        jd.core.model.classfile.LocalVariables empty = new jd.core.model.classfile.LocalVariables();
        assertFalse(empty.hasGenericSignatures());
    }

    @Test
    public void testAdditionalCoverageBranches() throws Exception {
        String source = """
                import java.io.Serializable;
                import java.util.ArrayList;
                import java.util.Collection;
                import java.util.Collections;
                import java.util.List;
                import java.util.Map;
                import java.util.Objects;
                import java.util.function.Supplier;

                public class CoverageBranches {
                    public static class BaseWithProtected {
                        protected static class ProtectedInner {}
                        public static final List<String> RAW_LIST = Collections.emptyList();
                        private static final List<Object> WIDENED_LIST = (List)RAW_LIST;
                    }

                    public static class SubOfProtected extends BaseWithProtected {
                        public ProtectedInner makeInner() {
                            return new ProtectedInner();
                        }
                    }

                    public static class ShadowBase {
                        public static class Entry {}
                        private static class HiddenEntry {}
                    }

                    public static class ShadowSub extends ShadowBase {
                        public Map.Entry<String, String> entry(Map<String, String> m) {
                            return m.entrySet().iterator().next();
                        }
                    }

                    public static class GenericHolder<T> {
                        private T value;
                        private T[] array;
                        private Collection<T> view;
                        private Class<T> clazz = (Class)Object.class;

                        public GenericHolder(T value) {
                            this.value = value;
                        }

                        public void setFromRaw(Object o, boolean flag, Object[] a, Object[] b) {
                            this.value = (T)o;
                            this.array = (T[])(flag ? a : b);
                            this.array[0] = (T)o;
                        }

                        public Collection<Object> viewAsObjects() {
                            return (Collection<Object>)(this.view = new ArrayList<>());
                        }

                        @SuppressWarnings("unchecked")
                        public Class<T> objectClass() {
                            return (Class<T>)Object.class;
                        }

                        @SuppressWarnings("unchecked")
                        public static <E> Class<E> staticObjectClass() {
                            return (Class<E>)Object.class;
                        }
                    }

                    public static class GenericSuper<T> {
                        public GenericSuper(Collection<T> c) {}
                        public <T> GenericSuper(Class<T> type) {}
                    }

                    public static class SubOfGenericSuper extends GenericSuper<String> {
                        public SubOfGenericSuper(Collection<? extends String> c) {
                            super((Collection<String>)c);
                        }
                        public SubOfGenericSuper(Class<? super Number> type) {
                            super(type);
                        }
                    }

                    public interface LocalClassVariants {
                        default Object noSyntheticFields() {
                            class Empty {
                                int x() { return 1; }
                            }
                            return new Empty();
                        }

                        default Object withNestedClass() {
                            class OuterLocal {
                                class Inner {}
                            }
                            return new OuterLocal();
                        }

                        default Object capturingLocalVar() {
                            int x = 42;
                            class Captures {
                                int get() { return x; }
                            }
                            return new Captures();
                        }

                        default Object withGenericField() {
                            class GenField<Z> {
                                Z value;
                            }
                            return new GenField<>();
                        }

                        default Object withGenericMethod() {
                            class GenMethod {
                                <Z> Z id(Z z) { return z; }
                            }
                            return new GenMethod();
                        }

                        default Object withClassSignature() {
                            class GenSuper extends ArrayList<String> {}
                            return new GenSuper();
                        }

                        static <M> Object inGenericMethodNoSig() {
                            class Plain {
                                int v() { return 2; }
                            }
                            return new Plain();
                        }

                        default Object withArrayField() {
                            class ArrField {
                                int[] data = new int[4];
                            }
                            return new ArrField();
                        }
                    }

                    public static void forEachVariants(Object raw, Map<String, List<String>> map) {
                        for (Object o : (Collection)raw) {
                            System.out.println(o);
                        }
                        for (int i : new int[] { 1, 2 }) {
                            System.out.println(i);
                        }
                        for (Map.Entry<String, List<String>> e : map.entrySet()) {
                            for (String s : (Collection<String>)e.getValue()) {
                                System.out.println(s);
                            }
                        }
                    }

                    public interface Factory<T> {
                        T get();
                    }

                    public static <T extends CharSequence & Serializable> void requireNonNullCases(Factory<T> f) {
                        String s = Objects.requireNonNull(f.get().toString());
                        System.out.println(s);
                        System.out.println(Objects.requireNonNull((CharSequence)f.get()));
                        List<CharSequence> out = useGeneric(f.get());
                        System.out.println(out);
                    }

                    public static <X extends CharSequence> List<X> useGeneric(X x) {
                        return Collections.singletonList(x);
                    }

                    public static <T> Supplier<T> rawSerializableDiamond(Object o) {
                        return new SupplierImpl<>((Serializable)o);
                    }

                    public static class SupplierImpl<T> implements Supplier<T> {
                        private final Serializable s;
                        public SupplierImpl(Serializable s) { this.s = s; }
                        @Override public T get() { return null; }
                    }
                }
                """;

        Loader loader = compileToZipLoader("CoverageBranches", source);
        for (String inner : new String[] {
                "CoverageBranches",
                "CoverageBranches$BaseWithProtected",
                "CoverageBranches$SubOfProtected",
                "CoverageBranches$ShadowSub",
                "CoverageBranches$GenericHolder",
                "CoverageBranches$SubOfGenericSuper",
                "CoverageBranches$LocalClassVariants",
                "CoverageBranches$SupplierImpl"
        }) {
            assertFalse(inner, decompile(inner, loader).isEmpty());
        }
    }

    @Test
    public void testReviewEdgeCases() throws Exception {
        String source = """
                import java.io.IOException;
                import java.io.Serializable;
                import java.util.ArrayList;
                import java.util.Collections;
                import java.util.List;
                import java.util.Objects;
                import java.util.function.Consumer;
                import java.util.function.Supplier;

                public class EdgeCases {
                    public static int doWhileOrAnd(boolean b, boolean c) {
                        int count = 0;
                        do {
                            count++;
                        } while (count < 2 || (b && c));
                        return count;
                    }

                    public static long shiftOfSum(int a, int b, int n) {
                        return (long)(a + b) << n;
                    }

                    public static <T extends Number> Object singletonSameName(Object o) {
                        return Collections.singleton(o);
                    }

                    public static <T> void useClassAndLambda(Class<T> type, Consumer<? super T> consumer) {
                        consumer.accept(null);
                    }

                    public static void callUseClassAndLambda() {
                        useClassAndLambda(String.class, s -> System.out.println(s.length()));
                    }

                    public static class Box<T> {
                        public Box(Class<? extends T> type, Consumer<T> action) {}
                        public Box(T value) {}
                    }

                    public static Box<String> callBoxWithLambda(String s) {
                        return new Box<>(s.getClass(), x -> System.out.println(x.length()));
                    }

                    public static class CheckedBox<E extends Exception> {
                        public CheckedBox(Class<E> type) throws E {}
                    }

                    public static void callCheckedBox(IOException e) throws IOException {
                        new CheckedBox<>(e.getClass());
                    }

                    public static class Loop {
                        public List<Integer> values = new ArrayList<>();
                    }

                    public static void loopNonGenericReceiver(Object o) {
                        for (Number n : ((Loop)o).values) {
                            System.out.println(n);
                        }
                    }

                    public static class Strings extends ArrayList<String> {}

                    public static void loopInheritedConcrete(Object o) {
                        for (CharSequence s : (Strings)o) {
                            System.out.println(s);
                        }
                    }

                    public static class Holder<T> {
                        public T value;
                        public List<T> values = new ArrayList<>();
                        public T[] arr;

                        public <T extends Number> void setOther(Holder<Object> other, Object o) {
                            other.value = o;
                            other.values.add(o);
                            other.arr[0] = o;
                        }
                    }

                    public static class Base {
                        public Base(Object owner) {}
                    }

                    public interface GenericIface<T> {
                        default Object make() {
                            class Local {
                                T value;
                            }
                            return new Local();
                        }

                        default Object makeCapturing() {
                            class Local extends Base {
                                Local() {
                                    super(GenericIface.this);
                                }
                            }
                            return new Local();
                        }

                        default Object makeWithAnonymous() {
                            class Local {
                                Supplier<GenericIface<T>> s = () -> GenericIface.this;
                            }
                            return new Local();
                        }

                        static <U extends Number> Object makeMethodGeneric() {
                            class Local {
                                Object get(Object o) {
                                    U value = (U)o;
                                    return value;
                                }
                            }
                            return new Local();
                        }
                    }

                    public interface Factory<T> {
                        T get();
                    }

                    public static <T extends CharSequence & Serializable> void overloadChecks(Factory<T> factory) {
                        use(Objects.requireNonNull((CharSequence)factory.get()));
                        accept((CharSequence)factory.get(), x -> use(x));
                    }

                    public static void use(CharSequence cs) {}
                    public static void use(Serializable s) {}
                    public static <T extends CharSequence> void accept(T value, Consumer<T> action) {}
                }
                """;

        Loader loader = compileToZipLoader("EdgeCases", source);
        String out = decompile("EdgeCases", loader);
        assertTrue(out, out.contains("count < 2 || b && c") || out.contains("count < 2 || (b && c)"));
        assertTrue(out, out.contains("(long)(a + b) << n"));
        assertFalse(out, out.contains("Collections.singleton((T)o)"));
        assertFalse(out, out.contains("useClassAndLambda((Class)String.class"));
        assertTrue(out, out.contains("new Box<>(s.getClass()") || out.contains("Box<String> callBoxWithLambda"));
        assertTrue(out, out.contains("new EdgeCases.CheckedBox<>(e.getClass())") || out.contains("new CheckedBox<>(e.getClass())"));
        assertFalse(out, out.contains("(Iterable<Number>)((Loop)o).values"));
        assertFalse(out, out.contains("(Iterable<CharSequence>)(Strings)o"));
        // Note: other.value = (T)o comes from pre-existing CheckCastAndConvertInstructionVisitor:291.
        assertFalse(out, out.contains("other.values.add((T)o)"));
        assertFalse(out, out.contains("other.arr[0] = (T)o"));

        String genericIface = decompile("EdgeCases$GenericIface", loader);
        assertFalse(genericIface, genericIface.contains("static class Local"));
    }

    @Test
    public void testQodoFixesAndCoverage() throws Exception {
        String source = """
                import java.util.ArrayList;
                import java.util.Collection;
                import java.util.List;
                import java.util.Objects;
                import java.util.function.Consumer;
                import java.util.function.IntSupplier;

                public class QodoCases {
                    public static class BaseVal {
                        private final int v;
                        public BaseVal(int v) { this.v = v; }
                        public int value() { return v; }
                    }

                    // Qodo #2: local class in interface default method forwarding a method-local
                    // value to super(...) without storing it in a synthetic field.
                    public interface ForwardingLocalIface {
                        default int make(int x) {
                            class Sub extends BaseVal {
                                Sub() {
                                    super(x);
                                }
                            }
                            return new Sub().value();
                        }
                    }

                    // Qodo #1: complex conditional with forward jump and startIndex > 1.
                    public static boolean complexBranch(int a, int b, int c, int d, int e) {
                        if (a == 0 || b == 0 || (c == 1 && d == 2) || e == 3) {
                            return true;
                        }
                        return false;
                    }

                    // Qodo #5: inner-class constructor with synthetic outer-this parameter,
                    // Class<T>, and contravariant sibling Consumer<? super T>.
                    public class OuterHost {
                        public class InnerConsumer<T> {
                            public InnerConsumer(Class<T> type, Consumer<? super T> action) {
                                action.accept(null);
                            }
                        }

                        public InnerConsumer<Number> create(Consumer<? super Number> consumer) {
                            return new InnerConsumer<>(Number.class, consumer);
                        }

                        public InnerConsumer<Number> createWithWildcard(long pad, Consumer<? super Number> consumer) {
                            return new InnerConsumer<>(Number.class, consumer);
                        }
                    }

                    // Qodo #6: generic local variable inside a lambda body.
                    public static <T> Consumer<List<T>> lambdaWithGenericLocal() {
                        return items -> {
                            List<T> copy = new ArrayList<>(items);
                            System.out.println(copy.size());
                        };
                    }

                    // Covers SourceWriterVisitor.writeMethodReferenceReceiver & hasTypeOfCast.
                    public static IntSupplier methodRefOnCast(Object o) {
                        return ((String)o)::length;
                    }

                    public static IntSupplier methodRefOnRequireNonNull(String s) {
                        return Objects.requireNonNull(s)::length;
                    }

                    // Covers ClassFile.referencesEnclosingMethodTypeParameter with local var sig.
                    public interface GenericMethodLocalIface {
                        static <U> Object makeLocal() {
                            class Plain {
                                int work() {
                                    List<String> list = new ArrayList<>();
                                    return list.size();
                                }
                            }
                            return new Plain();
                        }

                        static <U> Object makeLocalWithFieldSig() {
                            class WithField {
                                List<String> list = new ArrayList<>();
                            }
                            return new WithField();
                        }
                    }

                    // Covers ReplaceRedundantCastVisitor.isRawCastOfParameterizedResult.
                    public interface ListSupplier {
                        List<String> getList();
                    }

                    public static int rawCastOfParameterized(ListSupplier supplier) {
                        return ((Collection)supplier.getList()).size();
                    }

                    public static List<?> rawCastOfParameterizedSameType(ListSupplier supplier) {
                        return (List)supplier.getList();
                    }

                    // Covers Qodo #3 (erasureOf returning null for enclosing type variable).
                    public static class OuterGeneric<T> {
                        public class InnerCaller {
                            public void run(T value) {
                                Objects.requireNonNull(value);
                            }
                        }
                    }

                    // Covers SignatureWriter.isAccessibleInnerClass package-private path.
                    static class PackageInner {
                        static class Nested {}
                    }

                    public static PackageInner.Nested makeNested() {
                        return new PackageInner.Nested();
                    }
                }
                """;

        Loader loader = compileToZipLoader("QodoCases", source);
        String ifaceOut = decompile("QodoCases$ForwardingLocalIface", loader);
        assertFalse(ifaceOut, ifaceOut.contains("static class Sub"));

        String mainOut = decompile("QodoCases", loader);
        assertTrue(mainOut, mainOut.contains("complexBranch"));
        assertTrue(mainOut, mainOut.contains("lambdaWithGenericLocal"));
        assertTrue(mainOut, mainOut.contains("::length"));

        String outerHost = decompile("QodoCases$OuterHost", loader);
        assertTrue(outerHost, outerHost.contains("InnerConsumer"));

        assertFalse(decompile("QodoCases$GenericMethodLocalIface", loader).isEmpty());
        assertFalse(decompile("QodoCases$OuterGeneric", loader).isEmpty());
        assertFalse(decompile("QodoCases$PackageInner", loader).isEmpty());
    }

    private Loader compileToZipLoader(String className, String source) throws IOException {
        Path dir = tmp.newFolder().toPath();
        Path src = dir.resolve(className + ".java");
        Files.writeString(src, source, StandardCharsets.UTF_8);
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        int rc = compiler.run(null, null, null, "-g", "-d", dir.toString(), src.toString());
        if (rc != 0) {
            throw new AssertionError("javac failed with exit code " + rc);
        }
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos);
                Stream<Path> files = Files.walk(dir)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".class")).toList()) {
                String entry = dir.relativize(p).toString().replace('\\', '/');
                zos.putNextEntry(new ZipEntry(entry));
                Files.copy(p, zos);
                zos.closeEntry();
            }
        }
        return new ZipLoader(new ByteArrayInputStream(baos.toByteArray()));
    }
}
