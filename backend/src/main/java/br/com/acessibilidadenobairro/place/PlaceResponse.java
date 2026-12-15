package br.com.acessibilidadenobairro.place;

import java.math.BigDecimal;

public record PlaceResponse(Long id, String name, PlaceCategory category, BigDecimal latitude, BigDecimal longitude) {

    static PlaceResponse from(Place place){
        return new PlaceResponse(place.getId(), place.getName(), place.getCategory(), place.getLatitude(), place.getLongitude());
    }

}
