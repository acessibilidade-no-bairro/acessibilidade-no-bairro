package br.com.acessibilidadenobairro.place;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/places")
@RequiredArgsConstructor
public class PlaceController {
    private final PlaceService placeService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PlaceResponse create(@RequestBody @Valid CreatePlaceRequest placeRequest, Authentication authentication){
       return placeService.create(placeRequest, authentication.getName());
    }

    @GetMapping
    @ResponseStatus(HttpStatus.OK)
    public List<PlaceResponse> listAllPlaces(@ModelAttribute Filter filter, Authentication authentication ){
        String email = null;

        if (authentication != null){
            email = authentication.getName();
        }

        return placeService.listAllPlaces(email, filter);

    }

    @GetMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    public PlaceDetailResponse getDetail(@PathVariable Long id, Authentication authentication){
        String email = null;

        if (authentication != null){
            email = authentication.getName();
        }
        return placeService.getDetail(id, email);

    }


}
