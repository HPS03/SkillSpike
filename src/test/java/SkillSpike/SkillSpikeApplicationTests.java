package SkillSpike;

import SkillSpike.repository.ProblemRepository;
import SkillSpike.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class SkillSpikeApplicationTests {

	@Autowired ProblemRepository problems;
	@Autowired UserRepository users;

	@Test
	void contextLoadsAndSeedsData() {
		assertThat(problems.count()).isEqualTo(16);
		assertThat(users.findByUsername("admin")).isPresent();
	}

}
