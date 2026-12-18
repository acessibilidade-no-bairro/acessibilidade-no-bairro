package br.com.acessibilidadenobairro;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SwaggerDisabledOutsideDevelopmentTests {

	@Autowired
	private MockMvc mockMvc;

	@ParameterizedTest
	@CsvSource({"/swagger-ui.html", "/v3/api-docs"})
	void returnsNotFoundForApiDocumentation(String path) throws Exception {
		mockMvc.perform(get(path))
				.andExpect(status().isNotFound());
	}
}
