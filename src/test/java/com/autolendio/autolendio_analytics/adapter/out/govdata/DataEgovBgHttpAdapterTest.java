package com.autolendio.autolendio_analytics.adapter.out.govdata;

import com.autolendio.autolendio_analytics.application.dto.govdata.SourceDataset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class DataEgovBgHttpAdapterTest {

    private MockRestServiceServer server;
    private DataEgovBgHttpAdapter adapter;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://data.egov.bg/api");
        server = MockRestServiceServer.bindTo(builder).build();
        adapter = new DataEgovBgHttpAdapter(builder, 113);
    }

    @Test
    void readsATableAsRowsOfCells() {
        server.expect(requestTo("https://data.egov.bg/api/getResourceData"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("{\"resource_uri\":\"r1\"}"))
                .andRespond(withSuccess("""
                        {"success": true, "data": [["МАРКА", "МОДЕЛ"], ["БМВ", null]]}
                        """, MediaType.APPLICATION_JSON));

        assertEquals(List.of(List.of("МАРКА", "МОДЕЛ"), java.util.Arrays.asList("БМВ", null)), adapter.fetchTable("r1"));
    }

    @Test
    void unwrapsATableNestedOneLevelDeeper() {
        // The re-published January 2026 table came back as [[header, row, ...]].
        server.expect(requestTo("https://data.egov.bg/api/getResourceData"))
                .andRespond(withSuccess("""
                        {"success": true, "data": [[["МАРКА", "МОДЕЛ", "M1-употр."], ["БМВ", "БМВ 320 Д", "96"]]]}
                        """, MediaType.APPLICATION_JSON));

        List<List<String>> rows = adapter.fetchTable("r1");

        assertEquals(2, rows.size());
        assertEquals("M1-употр.", rows.get(0).get(2));
        assertEquals("96", rows.get(1).get(2));
    }

    @Test
    void listsOnlyRegistrationDatasetsAcrossPagesWithResourcesKeyedByUri() {
        server.expect(requestTo("https://data.egov.bg/api/listDatasets"))
                .andExpect(content().json("{\"page_number\":1}", false))
                .andRespond(withSuccess("""
                        {"success": true, "total_records": 2, "datasets": [
                          {"uri": "ds1", "name": "Регистрирани ППС към дата 01.10.2026", "descript": "за период от 01.01.2026 до 30.09.2026",
                           "updated_at": "2026-10-02 14:19:36",
                           "resource": {"r10": {"uri": "r10", "name": "10. Първоначално регистрирани ППС в страната по марка, модел и категория"}}},
                          {"uri": "ds2", "name": "Тежки ПТП по области", "resource": {}}
                        ]}
                        """, MediaType.APPLICATION_JSON));

        List<SourceDataset> datasets = adapter.listRegistrationDatasets();

        assertEquals(1, datasets.size());
        SourceDataset ds = datasets.get(0);
        assertEquals("ds1", ds.uri());
        assertEquals("r10", ds.resources().get(0).uri());
        assertNotNull(ds.updatedAt());
        server.verify();
    }
}
