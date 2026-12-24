package io.github.profetgit.wingingit.old.net;

import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Function;

/** How a value is written to and read from a message; the part of the later game's class of that name the mod uses. */
public interface StreamCodec<B, V> {
    V decode(B buf);

    void encode(B buf, V value);

    static <B, V> StreamCodec<B, V> of(BiConsumer<B, V> write, Function<B, V> read) {
        return new StreamCodec<>() {
            @Override
            public V decode(B buf) {
                return read.apply(buf);
            }

            @Override
            public void encode(B buf, V value) {
                write.accept(buf, value);
            }
        };
    }

    static <B, V> StreamCodec<B, V> unit(V value) {
        return of((buf, v) -> {}, buf -> value);
    }

    static <B, C, A> StreamCodec<B, C> composite(StreamCodec<? super B, A> a, Function<C, A> getA, Function<A, C> make) {
        return of((buf, v) -> a.encode(buf, getA.apply(v)), buf -> make.apply(a.decode(buf)));
    }

    static <B, C, A1, A2> StreamCodec<B, C> composite(StreamCodec<? super B, A1> a, Function<C, A1> getA, StreamCodec<? super B, A2> b, Function<C, A2> getB,
                                                      BiFunction<A1, A2, C> make) {
        return of((buf, v) -> {
            a.encode(buf, getA.apply(v));
            b.encode(buf, getB.apply(v));
        }, buf -> make.apply(a.decode(buf), b.decode(buf)));
    }

    interface Three<A1, A2, A3, C> {
        C make(A1 a, A2 b, A3 c);
    }

    static <B, C, A1, A2, A3> StreamCodec<B, C> composite(StreamCodec<? super B, A1> a, Function<C, A1> getA, StreamCodec<? super B, A2> b, Function<C, A2> getB,
                                                          StreamCodec<? super B, A3> c, Function<C, A3> getC, Three<A1, A2, A3, C> make) {
        return of((buf, v) -> {
            a.encode(buf, getA.apply(v));
            b.encode(buf, getB.apply(v));
            c.encode(buf, getC.apply(v));
        }, buf -> make.make(a.decode(buf), b.decode(buf), c.decode(buf)));
    }
}
