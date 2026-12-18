package nu.kson.portfolio.adapter.in.web;

import nu.kson.portfolio.application.homelab.port.in.GetHomelabSummaryUseCase;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

@RestController
@RequestMapping("/api/homelab")
public class HomelabController {

    private final GetHomelabSummaryUseCase summaries;

    public HomelabController(GetHomelabSummaryUseCase summaries) {
        this.summaries = summaries;
    }

    @GetMapping("/summary")
    public ResponseEntity<HomelabSummaryResponse> summary() {
        // TODO(loop): ResponseEntity.ok().cacheControl(CacheControl.maxAge(Duration.ofSeconds(30)).cachePublic())
        //       .body(HomelabSummaryResponse.from(summaries.getSummary()))
        throw new UnsupportedOperationException("TODO(loop)");
    }
}
