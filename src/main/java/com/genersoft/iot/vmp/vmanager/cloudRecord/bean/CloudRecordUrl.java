package com.genersoft.iot.vmp.vmanager.cloudRecord.bean;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CloudRecordUrl {

    private String filePath;
    private String playUrl;
    private String downloadUrl;
    private String fileName;
    private int id;

}
