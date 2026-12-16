package br.com.acessibilidadenobairro.place;

import br.com.acessibilidadenobairro.user.AppUser;
import br.com.acessibilidadenobairro.user.AppUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class PlaceService {

    private final PlaceRepository repository;
    private final AppUserRepository userRepository;

    @Transactional
    public PlaceResponse create(CreatePlaceRequest request, String email) {
        AppUser author = userRepository.findByEmail(email).orElseThrow();

        Place place = new Place(request.name(), request.category(), request.latitude(), request.longitude(), author);

        Place saved = repository.save(place);

        return PlaceResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<PlaceResponse> listAllPlaces(){

        List<PlaceResponse> frommed = repository.findTop500ByOrderById().stream().map(PlaceResponse::from).toList();

        return frommed;
    }
}
