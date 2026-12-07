package ua.kpi.comsys.vthreads;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

public final class PerformanceBenchmarkMain {

    private static final int WARMUP_REQUESTS = 1_000;
    private static final int MEASURED_REQUESTS = 10_000;
    private static final int DEFAULT_PLATFORM_POOL_SIZE = 200;
    private static final long BYTES_IN_MB = 1024 * 1024;

    private PerformanceBenchmarkMain() {
    }

    public static void main(String[] args) {
        int poolSize = args.length > 0 ? Integer.parseInt(args[0]) : DEFAULT_PLATFORM_POOL_SIZE;
        List<CreditAgency> agencies = SimulatedCreditAgency.defaultAgencies();

        System.out.printf(Locale.ROOT, "Java %s, %d CPU cores, max heap %d MB%n",
                Runtime.version(), Runtime.getRuntime().availableProcessors(),
                Runtime.getRuntime().maxMemory() / BYTES_IN_MB);
        System.out.printf(Locale.ROOT, "Warm-up: %,d requests, measured: %,d requests, platform pool size: %d%n%n",
                WARMUP_REQUESTS, MEASURED_REQUESTS, poolSize);

        List<BenchmarkResult> results = new ArrayList<>();
        results.add(run("ThreadPoolExecutor", () -> new ThreadPoolScoringEngine(agencies, poolSize)));
        results.add(run("CompletableFuture", () -> new CompletableFutureScoringEngine(agencies, poolSize)));
        results.add(run("Virtual Threads", () -> new VirtualThreadScoringEngine(agencies)));

        printReport(results);
    }

    private static BenchmarkResult run(String name, Supplier<AbstractScoringEngine> engineFactory) {
        System.out.printf(Locale.ROOT, "[%s] warm-up...%n", name);
        try (AbstractScoringEngine engine = engineFactory.get()) {
            fire(engine, WARMUP_REQUESTS);

            System.gc();
            ThreadMXBean threads = ManagementFactory.getThreadMXBean();
            threads.resetPeakThreadCount();
            HeapSampler heapSampler = HeapSampler.start();

            System.out.printf(Locale.ROOT, "[%s] measuring %,d requests...%n", name, MEASURED_REQUESTS);
            long start = System.nanoTime();
            LoadResult load = fire(engine, MEASURED_REQUESTS);
            long totalNanos = System.nanoTime() - start;

            long peakHeapMb = heapSampler.stop();
            long heapUsedMb = usedHeapMb();
            int peakThreads = threads.getPeakThreadCount();

            BenchmarkResult result = BenchmarkResult.of(name, load, totalNanos, peakThreads, heapUsedMb, peakHeapMb);
            System.out.printf(Locale.ROOT, "[%s] done in %.2f s%n%n", name, result.totalSeconds());
            return result;
        }
    }

    private static LoadResult fire(FinancialScoringEngine engine, int requests) {
        long[] latencies = new long[requests];
        AtomicInteger approved = new AtomicInteger();
        AtomicInteger failed = new AtomicInteger();

        try (ExecutorService clients = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < requests; i++) {
                int index = i;
                clients.submit(() -> {
                    long begin = System.nanoTime();
                    try {
                        if (engine.evaluateRequest(randomRequest()).approved()) {
                            approved.incrementAndGet();
                        }
                    } catch (AgencyUnavailableException e) {
                        failed.incrementAndGet();
                    }
                    latencies[index] = System.nanoTime() - begin;
                });
            }
        }
        return new LoadResult(latencies, approved.get(), failed.get());
    }

    private static CreditRequest randomRequest() {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        String taxId = String.format("%010d", random.nextLong(10_000_000_000L));
        BigDecimal amount = BigDecimal.valueOf(random.nextLong(100_000, 100_000_001), 2);
        int term = random.nextInt(1, 121);
        return new CreditRequest(taxId, amount, term);
    }

    private static long usedHeapMb() {
        Runtime runtime = Runtime.getRuntime();
        return (runtime.totalMemory() - runtime.freeMemory()) / BYTES_IN_MB;
    }

    private static void printReport(List<BenchmarkResult> results) {
        String header = String.format(Locale.ROOT, "%-20s %10s %14s %9s %9s %9s %14s %11s %11s %10s",
                "Approach", "Total, s", "Throughput/s", "p50, ms", "p95, ms", "p99, ms",
                "Peak OS thr.", "Heap, MB", "Peak heap", "Approved");
        System.out.println("=".repeat(header.length()));
        System.out.println(header);
        System.out.println("-".repeat(header.length()));
        for (BenchmarkResult r : results) {
            System.out.printf(Locale.ROOT, "%-20s %10.2f %14.1f %9d %9d %9d %14d %11d %11d %10d%n",
                    r.name(), r.totalSeconds(), r.throughput(), r.p50Ms(), r.p95Ms(), r.p99Ms(),
                    r.peakThreads(), r.heapUsedMb(), r.peakHeapMb(), r.approved());
        }
        System.out.println("=".repeat(header.length()));
    }

    private record LoadResult(long[] latenciesNanos, int approved, int failed) {
    }

    private record BenchmarkResult(
            String name,
            double totalSeconds,
            double throughput,
            long p50Ms,
            long p95Ms,
            long p99Ms,
            int peakThreads,
            long heapUsedMb,
            long peakHeapMb,
            int approved
    ) {

        static BenchmarkResult of(String name, LoadResult load, long totalNanos,
                                  int peakThreads, long heapUsedMb, long peakHeapMb) {
            long[] sorted = load.latenciesNanos().clone();
            Arrays.sort(sorted);
            double seconds = totalNanos / 1_000_000_000.0;
            return new BenchmarkResult(name, seconds, sorted.length / seconds,
                    percentileMs(sorted, 0.50), percentileMs(sorted, 0.95), percentileMs(sorted, 0.99),
                    peakThreads, heapUsedMb, peakHeapMb, load.approved());
        }

        private static long percentileMs(long[] sorted, double percentile) {
            int index = (int) Math.ceil(percentile * sorted.length) - 1;
            return TimeUnit.NANOSECONDS.toMillis(sorted[Math.max(index, 0)]);
        }
    }

    private static final class HeapSampler {

        private final ScheduledExecutorService scheduler;
        private final AtomicLong peakMb = new AtomicLong();

        private HeapSampler() {
            this.scheduler = Executors.newSingleThreadScheduledExecutor(
                    Thread.ofPlatform().daemon().name("heap-sampler").factory());
        }

        static HeapSampler start() {
            HeapSampler sampler = new HeapSampler();
            sampler.scheduler.scheduleAtFixedRate(
                    () -> sampler.peakMb.accumulateAndGet(usedHeapMb(), Math::max), 0, 20, TimeUnit.MILLISECONDS);
            return sampler;
        }

        long stop() {
            scheduler.shutdownNow();
            return Math.max(peakMb.get(), usedHeapMb());
        }
    }
}
