package com.fintech.apidocs;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

public record ApiErrorCodes(List<String> values) {

    public static ApiErrorCodes none() {
        return new ApiErrorCodes(List.of());
    }

    public static ApiErrorCodes of(Enum<?>[]... codes) {
        return new ApiErrorCodes(Stream.of(codes).flatMap(Arrays::stream).map(Enum::name).sorted().toList());
    }
}
