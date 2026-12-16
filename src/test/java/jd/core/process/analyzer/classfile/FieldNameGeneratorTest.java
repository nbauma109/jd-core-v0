package jd.core.process.analyzer.classfile;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FieldNameGeneratorTest {
    private static String name(String signature) {
        return FieldNameGenerator.generateName(signature, "value");
    }

    @Test
    public void primitiveTypes() {
        assertTrue(name("S").endsWith("Short"));
        assertTrue(name("V").endsWith("Void"));
        assertTrue(name("Z").endsWith("Boolean"));
        assertTrue(name("B").endsWith("Byte"));
        assertTrue(name("J").endsWith("Long"));
    }

    @Test
    public void undefinedIntegerTypesAreWrittenAsAnyType() {
        assertTrue(name("X").endsWith("X"));
    }

    @Test
    public void typeVariable() {
        assertTrue(name("TT;").endsWith("T"));
    }

    @Test
    public void wildcards() {
        assertTrue(name("Ljava/util/List<*>;").endsWith("ListOf_X"));
        assertTrue(name("Ljava/util/List<+Ljava/lang/Number;>;").endsWith("ListOf_Extends_JavaLangNumber"));
        assertTrue(name("Ljava/util/List<-Ljava/lang/Number;>;").endsWith("ListOf_Super_JavaLangNumber"));
    }

    @Test
    public void severalTypeArguments() {
        assertTrue(name("Ljava/util/Map<Ljava/lang/String;Ljava/lang/Integer;>;").endsWith("MapOf_JavaLangStringAnd_JavaLangInteger"));
    }

    @Test
    public void arrays() {
        assertTrue(name("[[I").contains("Array2dOfInt"));
        assertTrue(name("[I").contains("ArrayOfInt"));
    }
}
