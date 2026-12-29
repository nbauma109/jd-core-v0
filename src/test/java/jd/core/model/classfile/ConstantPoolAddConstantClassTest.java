package jd.core.model.classfile;

import org.apache.bcel.classfile.Constant;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class ConstantPoolAddConstantClassTest {

    private static ConstantPool newConstantPool() {
        return new ConstantPool(new org.apache.bcel.classfile.ConstantPool(new Constant[0]));
    }

    @Test
    public void testAddConstantClassArrayDescriptor() {
        ConstantPool cp = newConstantPool();
        int utf8Index = cp.addConstantUtf8("[Ljava/lang/String;");
        int classIndex = cp.addConstantClass(utf8Index);
        assertEquals("[Ljava/lang/String;", cp.getConstantClassName(classIndex));
    }

    @Test
    public void testAddConstantClassInvalidDescriptor() {
        ConstantPool cp = newConstantPool();
        int utf8Index = cp.addConstantUtf8("Ljava/lang/String;");
        int classIndex = cp.addConstantClass(utf8Index);
        assertEquals("Ljava/lang/String;", cp.getConstantClassName(classIndex));
    }
}
