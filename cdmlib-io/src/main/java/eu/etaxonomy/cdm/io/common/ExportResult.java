/**
* Copyright (C) 2015 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.io.common;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import eu.etaxonomy.cdm.common.IoResultBase;

/**
 * @author cmathew
 * @since 31 Jul 2015
 */
public class ExportResult extends IoResultBase {

    private static final long serialVersionUID = 6843406252245776806L;

    private static final DateTimeFormatter TIMESTAMP_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter TIME_ONLY_FORMAT =
            DateTimeFormatter.ofPattern("HH:mm:ss");

    private ExportResultState state;

    //resulting files
    private ExportDataWrapper<?> data ;

    private ExportType exportType;

    private LocalDateTime startTime;
    private LocalDateTime endTime;

// **************************** FACTORY ****************************************/

    public static ExportResult NewInstance(ExportResultType type){
        return new ExportResult(type);
    }

    public static ExportResult NewNoDataInstance(ExportResultType type){
        ExportResult result = new ExportResult(type);
        result.state = ExportResultState.SUCCESS_BUT_NO_DATA;
        return result;
    }


// *********************** CONSTRUCTOR *****************************************/

    private ExportResult(ExportResultType type) {
        if (type == null){
            type = ExportResultType.LIST_BYTE_ARRAY;
        }
        state = ExportResultState.SUCCESS;
        if (type.equals(ExportResultType.BYTE_ARRAY)){
            data = ExportDataWrapper.NewByteArrayInstance();
        }else if (type.equals(ExportResultType.LIST_BYTE_ARRAY)){
            data = ExportDataWrapper.NewListByteArrayInstance();
        }else if (type.equals(ExportResultType.MAP_BYTE_ARRAY)){
            data = ExportDataWrapper.NewMapByteArrayInstance();
        }else if (type.equals(ExportResultType.FILE_HANDLE)){
            data = ExportDataWrapper.NewFileHandleInstance();
        }
    }

    public enum ExportResultState{
        SUCCESS_BUT_NO_DATA,   //Only if NO data at all is exported, if only 1 class is exported use SUCCESS
        SUCCESS,               //All configured data exported, no warning, no errors
        SUCCESS_WITH_WARNING,   //All data exported but with some warnings
        FINISHED_WITH_ERROR,    //Probably all data exported but with errors
        INCOMPLETE_WITH_ERROR,  //Run to the end, but in the middle there might be "larger" amounts of data missing, e.g. some parts did not run to the end
        CANCELED,              //Export canceled by the user
        ABORTED,                //An handled exception occurred that lead to abort the export
        ;
    }

// **************** GETTER /SETTER *********************/

    public boolean isSuccess(){
        return state == ExportResultState.SUCCESS || state == ExportResultState.SUCCESS_WITH_WARNING;
    }

    public ExportResultState getState() {return state;}
    public void setState(ExportResultState state) {this.state = state;}


    public ExportDataWrapper<?> getExportData() {return data;}
    public void setExportData(ExportDataWrapper<?> data) {this.data = data;}
    public void addExportData(byte[] exportData) {
        data.addExportData(exportData);
    }
    public void putExportData(String tableName, byte[] exportData) {
        data.putExportData(tableName, exportData);
    }

    /**
     * Attaches a server-side temp-file handle (for {@link ExportResultType#FILE_HANDLE}).
     */
    @SuppressWarnings("unchecked")
    public void setExportFileHandle(ExportFileHandle handle) {
        if (data == null || data.getType() != ExportResultType.FILE_HANDLE) {
            data = ExportDataWrapper.NewFileHandleInstance();
        }
        ((ExportDataWrapper<ExportFileHandle>) data).setFileHandle(handle);
    }

    public ExportFileHandle getExportFileHandle() {
        if (data == null || data.getType() != ExportResultType.FILE_HANDLE) {
            return null;
        }
        Object payload = data.getExportData();
        return payload instanceof ExportFileHandle ? (ExportFileHandle) payload : null;
    }


    @Override
    protected void setExceptionState() {
        state = ExportResultState.INCOMPLETE_WITH_ERROR;
    }

    @Override
    public void setAborted() {this.state = ExportResultState.ABORTED;}

    @Override
    public String toString() {
        return state.toString();
    }

    public void merge(ExportResult invoke) {
        // TODO implemented
    }

    public void addError(String message, CdmExportBase<?,?,?,?> exportBase, String location) {
        this.addError(message,  exportBase.getClass().getSimpleName() + "." + location);
    }

    public ExportType getExportType() {
        return exportType;
    }

    public void setExportType(ExportType exportType) {
        this.exportType = exportType;
    }

    public LocalDateTime getStartTime() {
        return startTime;
    }

    public void setStartTime(LocalDateTime startTime) {
        this.startTime = startTime;
    }

    public LocalDateTime getEndTime() {
        return endTime;
    }

    public void setEndTime(LocalDateTime endTime) {
        this.endTime = endTime;
    }

    /**
     * Sets both timestamps; typically called when the shared export finishes.
     */
    public void setExportPeriod(LocalDateTime startTime, LocalDateTime endTime) {
        this.startTime = startTime;
        this.endTime = endTime;
    }

    @Override
    protected void addShortDescription(StringBuffer report) {
        if (this.isSuccess()){
            report.append("\n" + "Export was successfull.");
        }

        if (!this.isSuccess()){
            report.append("\n" + "Export had some problems.");
        }
        String durationLine = formatDurationLine();
        if (durationLine != null) {
            report.append("\n").append(durationLine);
        }
    }

    /**
     * {@code Duration: 1m 23s (2026-12-15 21:00:00 - 2026-12-15 21:01:23)} or {@code null}
     * if start/end are incomplete.
     */
    public String formatDurationLine() {
        if (startTime == null || endTime == null) {
            return null;
        }
        String endFormatted = startTime.toLocalDate().equals(endTime.toLocalDate())
                ? TIME_ONLY_FORMAT.format(endTime)
                : TIMESTAMP_FORMAT.format(endTime);
        return "Duration: " + formatHumanDuration(Duration.between(startTime, endTime))
                + " (" + TIMESTAMP_FORMAT.format(startTime)
                + " - " + endFormatted + ")";
    }

    static String formatHumanDuration(Duration duration) {
        if (duration == null) {
            return "0s";
        }
        if (duration.isNegative()) {
            duration = duration.negated();
        }
        long totalSeconds = duration.getSeconds();
        long millis = duration.toMillis();
        if (totalSeconds <= 0) {
            return millis + "ms";
        }
        long hours = totalSeconds / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        long seconds = totalSeconds % 60;
        StringBuilder sb = new StringBuilder();
        if (hours > 0) {
            sb.append(hours).append("h ");
        }
        if (hours > 0 || minutes > 0) {
            sb.append(minutes).append("m ");
        }
        sb.append(seconds).append("s");
        return sb.toString().trim();
    }
}