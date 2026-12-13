package com.example.coffee;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.coffee.event.Drink;
import com.example.coffee.store.InventoryStore;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@org.springframework.security.test.context.support.WithMockUser(roles = "USER")
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_EACH_TEST_METHOD)
class CoffeeApplicationTests {
	@Autowired
	private MockMvc mockMvc;
	@Autowired
	private InventoryStore inventory;

	@Test
	void scenarioReservesCorrectlyAndRejectsWithoutPartialDeduction() throws Exception {
		String latte1 = place("C1", Drink.LATTE);
		assertStatus(latte1, "READY");
		assertThat(inventory.beansG()).isEqualTo(72);
		assertThat(inventory.milkMl()).isEqualTo(200);

		String cappuccino = place("C1", Drink.CAPPUCCINO);
		assertStatus(cappuccino, "READY");
		assertThat(inventory.beansG()).isEqualTo(54);
		assertThat(inventory.milkMl()).isEqualTo(80);

		String rejectedLatte = place("C1", Drink.LATTE);
		assertStatus(rejectedLatte, "REJECTED");
		assertThat(inventory.beansG()).isEqualTo(54);
		assertThat(inventory.milkMl()).isEqualTo(80);

		assertStatus(place("C1", Drink.ESPRESSO), "READY");
		assertThat(inventory.beansG()).isEqualTo(36);
		assertStatus(place("C1", Drink.ESPRESSO), "READY");
		assertThat(inventory.beansG()).isEqualTo(18);
	}

	private String place(String customerId, Drink drink) throws Exception {
		MvcResult result = mockMvc.perform(post("/orders")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"customerId\":\"" + customerId + "\",\"drink\":\"" + drink + "\"}"))
				.andExpect(status().isAccepted())
				.andReturn();
		return result.getResponse().getContentAsString();
	}

	private void assertStatus(String correlationId, String expected) throws Exception {
		mockMvc.perform(get("/orders/{id}", correlationId))
				.andExpect(status().isOk())
				.andExpect(content().string(expected));
	}
}
