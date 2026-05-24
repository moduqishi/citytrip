package com.citytrip.service.domain.planning;

import com.citytrip.model.dto.GenerateReqDTO;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ItineraryRequestNormalizerTest {

    @Test
    void shouldNormalizeDefaultsAndMustVisitKeywordsWithoutNaturalLanguagePromotion() {
        GenerateReqDTO req = new GenerateReqDTO();
        req.setMustVisitPoiNames(List.of(" IFS ", "", "IFS"));

        GenerateReqDTO normalized = new ItineraryRequestNormalizer().normalize(req);

        assertThat(normalized.getCityName()).isEqualTo("成都");
        assertThat(normalized.getCityCode()).isEqualTo("CD");
        assertThat(normalized.getTripDays()).isEqualTo(1.0);
        assertThat(normalized.getMustVisitPoiNames()).containsExactly("IFS", "ifs");
    }
}
