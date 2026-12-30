package com.canteen.common;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class CanteenStatusController {

    private final CanteenStatusService statusService;

    public CanteenStatusController(CanteenStatusService statusService) {
        this.statusService = statusService;
    }

    public record UpdateCanteenStatusRequest(@NotBlank String status, String note) {}

    @GetMapping("/canteen/status")
    public CanteenStatusService.CanteenStatusView getPublicStatus() {
        return statusService.getStatus();
    }

    @PostMapping("/staff/canteen/status")
    public CanteenStatusService.CanteenStatusView updateStatus(@Valid @RequestBody UpdateCanteenStatusRequest req) {
        try {
            return statusService.updateStatus(req.status(), req.note());
        } catch (IllegalArgumentException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_CANTEEN_STATUS",
                    "Status must be OPEN, LUNCH_BREAK, or HOLIDAY.");
        }
    }
}
