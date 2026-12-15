package br.com.acessibilidadenobairro.place;

import br.com.acessibilidadenobairro.user.AppUser;
import br.com.acessibilidadenobairro.user.AppUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
}
