package com.example.agent;

import dev.langchain4j.agent.tool.Tool;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.TimeZone;

public class SystemTool {

    @Tool("Returns the current local date, time, and timezone of the user's system.")
    public String getCurrentDateTimeAndLocation() {
        ZonedDateTime now = ZonedDateTime.now();
        String formattedDate = now.format(DateTimeFormatter.ofPattern("EEEE, MMMM dd, yyyy"));
        String formattedTime = now.format(DateTimeFormatter.ofPattern("HH:mm:ss (z)"));
        String timezoneId = TimeZone.getDefault().getID();

        return String.format("Current Date: %s\nCurrent Time: %s\nSystem Timezone: %s",
                formattedDate, formattedTime, timezoneId);
    }

    @Tool("Returns the approximate location information based on the system's timezone setting.")
    public String getApproximateLocation() {
        String timezoneId = TimeZone.getDefault().getID();
        return "The system is currently set to the '" + timezoneId
                + "' timezone, which roughly corresponds to the user's local region.";
    }
}
