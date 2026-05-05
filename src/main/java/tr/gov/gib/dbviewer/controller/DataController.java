package tr.gov.gib.dbviewer.controller;

import tr.gov.gib.dbviewer.model.ColumnInfo;
import tr.gov.gib.dbviewer.model.ConnectionSession;
import tr.gov.gib.dbviewer.service.ExcelExporter;
import tr.gov.gib.dbviewer.service.MetadataService;
import tr.gov.gib.dbviewer.service.QueryService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api")
public class DataController {

    @Autowired private MetadataService metadataService;
    @Autowired private QueryService    queryService;
    @Autowired private ExcelExporter   excelExporter;

    @GetMapping("/schemas/{schema}/tables/{table}/columns")
    public ResponseEntity<?> columns(
            @PathVariable String schema,
            @PathVariable String table,
            HttpSession session) {
        ConnectionSession cs = ConnectionController.getSession(session);
        if (cs == null) return ResponseEntity.status(401).body(Map.of("error", "Oturum yok."));
        try {
            List<ColumnInfo> cols = metadataService.getColumns(cs, schema, table);
            return ResponseEntity.ok(cols);
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/schemas/{schema}/tables/{table}/data")
    public ResponseEntity<?> data(
            @PathVariable String schema,
            @PathVariable String table,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam Map<String, String> allParams,
            HttpSession session) {
        ConnectionSession cs = ConnectionController.getSession(session);
        if (cs == null) return ResponseEntity.status(401).body(Map.of("error", "Oturum yok."));

        Map<String, String> filters = extractFilters(allParams);

        try {
            List<Map<String, Object>> rows  = queryService.fetchData(cs, schema, table, filters, page);
            long                      count = queryService.fetchCount(cs, schema, table, filters);
            int totalPages = Math.max(1, (int) Math.ceil((double) count / QueryService.PAGE_SIZE));

            Map<String, Object> result = new HashMap<>();
            result.put("rows",       rows);
            result.put("totalRows",  count);
            result.put("page",       page);
            result.put("totalPages", totalPages);
            result.put("pageSize",   QueryService.PAGE_SIZE);
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/schemas/{schema}/tables/{table}/export")
    public void export(
            @PathVariable String schema,
            @PathVariable String table,
            @RequestParam Map<String, String> allParams,
            HttpSession session,
            HttpServletResponse response) throws Exception {
        ConnectionSession cs = ConnectionController.getSession(session);
        if (cs == null) { response.sendError(401, "Oturum yok."); return; }

        Map<String, String> filters = extractFilters(allParams);

        List<ColumnInfo> cols = metadataService.getColumns(cs, schema, table);
        List<String> colNames = new ArrayList<>();
        for (ColumnInfo col : cols) colNames.add(col.getName());

        List<Map<String, Object>> all = new ArrayList<>();
        int p = 0;
        while (all.size() < 100_000) {
            List<Map<String, Object>> batch = queryService.fetchData(cs, schema, table, filters, p++);
            if (batch.isEmpty()) break;
            all.addAll(batch);
        }

        byte[] xlsx = excelExporter.export(colNames, all);

        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setHeader("Content-Disposition", "attachment; filename=\"" + table + ".xlsx\"");
        response.setContentLength(xlsx.length);
        response.getOutputStream().write(xlsx);
    }

    private Map<String, String> extractFilters(Map<String, String> params) {
        Map<String, String> filters = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : params.entrySet()) {
            if (e.getKey().startsWith("filter_")) {
                filters.put(e.getKey().substring(7), e.getValue());
            }
        }
        return filters;
    }
}