package jd.core.test;

/** The wrapper of this takes the self type of the class (the shape of commons-io IOBaseStream.asBaseStream) */
public interface SelfBoundTypeCast<T, S extends SelfBoundTypeCast<T, S>> {

    @SuppressWarnings("unchecked")
    default Wrapper<T, S> wrap() {
        return new Wrapper<>((S) this);
    }

    final class Wrapper<T, S extends SelfBoundTypeCast<T, S>> {
        private final S delegate;

        Wrapper(S delegate) {
            this.delegate = delegate;
        }

        S get() {
            return delegate;
        }
    }
}
