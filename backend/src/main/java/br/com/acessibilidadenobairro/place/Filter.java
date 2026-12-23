package br.com.acessibilidadenobairro.place;

import java.util.List;

public record Filter(PlaceCategory category, List<Criterion> criterion) {


    public Filter {

        if (criterion == null ){
            criterion = List.of();
        }

    }

}
