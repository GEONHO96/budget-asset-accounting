package com.arca.asset.web;

import com.arca.asset.domain.AssetStatus;
import com.arca.asset.dto.AssetCreateRequest;
import com.arca.asset.dto.AssetDisposalRequest;
import com.arca.asset.dto.AssetDisposalResponse;
import com.arca.asset.dto.AssetResponse;
import com.arca.asset.service.AssetService;
import com.arca.common.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/assets")
@RequiredArgsConstructor
public class AssetController {

    private final AssetService assetService;

    @PostMapping
    public ApiResponse<AssetResponse> register(@Valid @RequestBody AssetCreateRequest req) {
        return ApiResponse.ok(assetService.register(req));
    }

    @GetMapping("/{id}")
    public ApiResponse<AssetResponse> findOne(@PathVariable Long id) {
        return ApiResponse.ok(assetService.findById(id));
    }

    @GetMapping
    public ApiResponse<List<AssetResponse>> findList(
            @RequestParam(required = false) AssetStatus status) {
        return ApiResponse.ok(assetService.findByStatus(status));
    }

    /**
     * 처분. 처분손익 = disposal_amount − book_value 자동 계산 후 전표 생성.
     * 자산 상태 → DISPOSED.
     */
    @PostMapping("/{id}/dispose")
    public ApiResponse<AssetDisposalResponse> dispose(@PathVariable Long id,
                                                       @Valid @RequestBody AssetDisposalRequest req) {
        return ApiResponse.ok(assetService.dispose(id, req));
    }
}
