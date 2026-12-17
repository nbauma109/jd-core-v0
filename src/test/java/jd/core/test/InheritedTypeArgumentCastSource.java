package jd.core.test;

import java.util.stream.BaseStream;

public interface InheritedTypeArgumentCastSource<E, B extends BaseStream<E, B>> {
    B unwrap();
}
