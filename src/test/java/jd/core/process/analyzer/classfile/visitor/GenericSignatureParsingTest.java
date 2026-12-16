package jd.core.process.analyzer.classfile.visitor;

import static org.junit.Assert.assertEquals;

import java.util.List;

import org.junit.Test;

public class GenericSignatureParsingTest {
    @Test
    public void typeArgumentsOfAType() {
        assertEquals(List.of("*", "*"), CheckCastAndConvertInstructionVisitor.typeArguments("**>;"));
        assertEquals(List.of("TO;", "+Ljava/lang/Number;", "-TT;", "[TK;", "Ljava/util/List<TV;>;"),
                CheckCastAndConvertInstructionVisitor.typeArguments("TO;+Ljava/lang/Number;-TT;[TK;Ljava/util/List<TV;>;>;"));
        assertEquals(List.of("[I"), CheckCastAndConvertInstructionVisitor.typeArguments("[I>;"));
    }

    @Test
    public void typeParametersOfAClass() {
        assertEquals(List.of("T", "R", "E"),
                CheckCastAndConvertInstructionVisitor.typeParameterNames("<T:Ljava/lang/Object;R:Ljava/lang/Object;E:Ljava/lang/Throwable;>Ljava/lang/Object;"));
        // an interface bound only, and a bound which has type arguments
        assertEquals(List.of("K", "V"),
                CheckCastAndConvertInstructionVisitor.typeParameterNames("<K::Ljava/lang/Comparable<TK;>;V:Ljava/util/List<TV;>;>Ljava/lang/Object;"));
        assertEquals(List.of("T"),
                CheckCastAndConvertInstructionVisitor.typeParameterNames("<T:Ljava/lang/Object;>Ljava/lang/Object;Ljava/util/function/Supplier<TT;>;"));
    }

    @Test
    public void classWithoutTypeParameters() {
        assertEquals(List.of(), CheckCastAndConvertInstructionVisitor.typeParameterNames("Ljava/lang/Object;"));
        assertEquals(List.of(), CheckCastAndConvertInstructionVisitor.typeParameterNames(""));
    }

    @Test
    public void endOfATypeOfEachKind() {
        assertEquals(2, CheckCastAndConvertInstructionVisitor.endOfType("[I", 0));
        assertEquals(3, CheckCastAndConvertInstructionVisitor.endOfType("[[I", 0));
        assertEquals(3, CheckCastAndConvertInstructionVisitor.endOfType("TT;I", 0));
        assertEquals(21, CheckCastAndConvertInstructionVisitor.endOfType("Ljava/util/List<TV;>;I", 0));
        assertEquals(4, CheckCastAndConvertInstructionVisitor.endOfType("[TT;I", 0));
    }
}
