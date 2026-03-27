package com.example.aggregator.service;


public sealed interface ServiceResult<T> permits ServiceResult.Ok, ServiceResult.Failed, ServiceResult.Absent {

    static <T> ServiceResult<T> ok(T data)   { return new Ok<>(data); }
    static <T> ServiceResult<T> failed()     { return new Failed<>(); }
    static <T> ServiceResult<T> absent()     { return new Absent<>(); }

    default boolean isOk()     { return this instanceof Ok<T>; }
    default boolean isFailed() { return this instanceof Failed<T>; }
    default boolean isAbsent() { return this instanceof Absent<T>; }

    default T data() {
        if (this instanceof Ok<T> ok) return ok.data();
        throw new IllegalStateException("No data available for result state: " + this.getClass().getSimpleName());
    }

    record Ok<T>(T data)  implements ServiceResult<T> {}
    record Failed<T>()    implements ServiceResult<T> {}
    record Absent<T>()    implements ServiceResult<T> {}
}
