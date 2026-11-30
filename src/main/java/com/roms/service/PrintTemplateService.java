package com.roms.service;

import com.roms.dto.event.PrintJobEvent;

public interface PrintTemplateService {

    String renderPreviewHtml(PrintJobEvent.JobType type, String paperSize);
}
