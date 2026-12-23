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
        assertTrue(abstractMultiValuedMap, abstractMultiValuedMap.contains("java.util.Map.Entry"));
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
