package com.canteen.card;

import com.canteen.common.ApiException;
import com.canteen.common.QrCodeService;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@Profile("demo")
@RequestMapping("/api/demo/cards")
public class DemoCardsController {

    public record DemoCardInfo(String govtIdCode, String name, String rankCategory, String qrUrl) {}

    private static final Map<String, String> DEMO_TOKENS = Map.of(
            "POL1001", "TNP-DEMO-CARD-1001",
            "POL1002", "TNP-DEMO-CARD-1002",
            "POL1003", "TNP-DEMO-CARD-1003",
            "POL1004", "TNP-DEMO-CARD-1004"
    );

    private final QrCodeService qrCodeService;

    public DemoCardsController(QrCodeService qrCodeService) {
        this.qrCodeService = qrCodeService;
    }

    @GetMapping
    public List<DemoCardInfo> listDemoCards() {
        return List.of(
                new DemoCardInfo("POL1001", "Arun Kumar (Demo)", "CONSTABLE", "/api/demo/cards/POL1001/qr"),
                new DemoCardInfo("POL1002", "Meena Devi (Demo)", "HEAD_CONSTABLE", "/api/demo/cards/POL1002/qr"),
                new DemoCardInfo("POL1003", "Senthil Nathan (Demo)", "INSPECTOR", "/api/demo/cards/POL1003/qr"),
                new DemoCardInfo("POL1004", "Priya Shankar (Demo)", "CONSTABLE", "/api/demo/cards/POL1004/qr")
        );
    }

    @GetMapping("/{govtIdCode}/qr")
    public ResponseEntity<byte[]> qrPng(@PathVariable String govtIdCode) {
        String token = DEMO_TOKENS.get(govtIdCode.toUpperCase());
        if (token == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "CARD_NOT_FOUND", "Demo card not found.");
        }
        byte[] png = qrCodeService.generatePng(token, 280);
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .body(png);
    }
}
