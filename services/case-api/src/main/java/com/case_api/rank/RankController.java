package com.case_api.rank;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Product rank endpoint. No Spring profile {@code lab}.
 */
@RestController
@RequestMapping("/apis/spikes")
public class RankController {

	private final RankService rankService;

	public RankController(RankService rankService) {
		this.rankService = rankService;
	}

	@PostMapping("/{spikeId}/rankings")
	public RankResponse rank(@PathVariable("spikeId") Long spikeId) {
		return rankService.rank(spikeId);
	}
}
