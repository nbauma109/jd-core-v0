package jd.core.test;

import java.util.function.BiConsumer;
import java.util.function.Supplier;
import java.util.stream.BaseStream;
import java.util.stream.Stream;

/** The cast of a call which has a lambda argument is written once, before the call (the shape of commons-io IOBaseStream) */
public abstract class CastAroundLambdaArgument<T, S extends BaseStream<T, S>, B extends BaseStream<T, B>> {

    abstract B unwrap();

    abstract S wrap(B delegate);

    public S onClose(Runnable closeHandler) {
        return wrap(unwrap().onClose(() -> run(closeHandler)));
    }

    public S onClose(Runnable first, Runnable second) {
        return wrap(unwrap().onClose(() -> {
            run(first);
            run(second);
        }));
    }

    /** The returned call is cast to the type variable (its receiver is raw), and its arguments are lambdas */
    // (java:S1612: the shape under test is the lambda, not the method reference)
    @SuppressWarnings({ "unchecked", "java:S1612" })
    public <R> R collect(Supplier<R> supplier, BiConsumer<R, ? super T> accumulator, BiConsumer<R, R> combiner) {
        return ((Stream<T>) unwrap()).collect(() -> supplier.get(), (r, t) -> accept(accumulator, r, t),
                (r, u) -> accept(combiner, r, u));
    }

    @SuppressWarnings({ "rawtypes", "unchecked" })
    private static void accept(BiConsumer consumer, Object first, Object second) {
        consumer.accept(first, second);
    }

    /** An expression lambda which has a lambda in its body: the return is not written after it */
    public java.util.function.Function<Integer, Supplier<Integer>> nested(Supplier<Integer> supplier) {
        return base -> Holder.of(() -> supplier.get() + base);
    }

    private static final class Holder {
        static Supplier<Integer> of(Supplier<Integer> supplier) {
            return supplier;
        }
    }

    private static void run(Runnable runnable) {
        runnable.run();
    }
}
