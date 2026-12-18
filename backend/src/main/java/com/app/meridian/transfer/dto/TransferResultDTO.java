package com.app.meridian.transfer.dto;

import java.util.List;

/** How many people moved, plus anything the superadmin still has to sort out by hand. */
public record TransferResultDTO(int transferred, List<String> notes) {
}
