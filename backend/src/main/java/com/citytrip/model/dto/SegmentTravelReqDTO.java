package com.citytrip.model.dto;

/**
 * 接收前端为某一段路线选择的出行方式和出发坐标，用于重新计算该段交通。
 */
public record SegmentTravelReqDTO(String mode) {
}
