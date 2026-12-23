package dev.anvilcraft.thermaltest;

import java.util.function.BooleanSupplier;

/// 等待条件满足后，在客户端线程执行一次操作。
record ClientStep(String condition, BooleanSupplier ready, Runnable action) {
}
