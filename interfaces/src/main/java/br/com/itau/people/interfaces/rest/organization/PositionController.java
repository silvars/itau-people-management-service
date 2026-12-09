package br.com.itau.people.interfaces.rest.organization;

import br.com.itau.people.application.organization.CreatePositionCommand;
import br.com.itau.people.application.organization.usecase.CreatePosition;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class PositionController {

  private final CreatePosition createPosition;

  PositionController(CreatePosition createPosition) {
    this.createPosition = createPosition;
  }

  @PostMapping(path = "/positions", version = "1")
  @ResponseStatus(HttpStatus.CREATED)
  PositionResponse create(@RequestBody CreatePositionRequest request) {
    return PositionResponse.from(
        createPosition.execute(new CreatePositionCommand(request.title(), request.level())));
  }
}
