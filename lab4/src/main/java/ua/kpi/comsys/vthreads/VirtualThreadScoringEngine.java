package ua.kpi.comsys.vthreads;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public class VirtualThreadScoringEngine extends AbstractScoringEngine {

    public VirtualThreadScoringEngine(List<CreditAgency> agencies) {
        super(agencies);
    }

    @Override
    protected List<RiskScore> collectScores(CreditRequest request) {
        List<Callable<RiskScore>> tasks = agencies.stream()
                .<Callable<RiskScore>>map(agency -> () -> agency.assess(request))
                .toList();
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<RiskScore> scores = new ArrayList<>(tasks.size());
            for (Future<RiskScore> future : executor.invokeAll(tasks)) {
                scores.add(future.get());
            }
            return scores;
        } catch (InterruptedException e) {
            throw interrupted(e);
        } catch (ExecutionException e) {
            throw unwrap(e);
        }
    }
}
