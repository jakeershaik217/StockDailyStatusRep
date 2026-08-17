package StockDailypublisher;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Properties;
import java.util.stream.Collectors;

import javax.mail.Message;
import javax.mail.MessagingException;
import javax.mail.Multipart;
import javax.mail.PasswordAuthentication;
import javax.mail.Session;
import javax.mail.Transport;
import javax.mail.internet.InternetAddress;
import javax.mail.internet.MimeBodyPart;
import javax.mail.internet.MimeMessage;
import javax.mail.internet.MimeMultipart;

import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import com.RestAssured.RestPackage.RestAssuredClass;
import com.computaion.classes.ThreadPackage;

public class StockPublishTest {

    private static final double SLAB = 4.98;
    private static List<HashMap<String, Object>> companyAllDataList;
    private static final List<HashMap<String, Double>> companyPercentageList = new ArrayList<>();
    private List<HashMap<String, Object>> companyFinalData = new ArrayList<>();
    private String body = "<tbody>";

    @Test(priority = -2)
    public static void fetchAllStocksData() {
        RestAssuredClass client = new RestAssuredClass();
        companyAllDataList = client.getAllCompaniesData();
        if (companyAllDataList == null) {
            throw new IllegalStateException("Stock data provider returned null");
        }
    }

    @DataProvider(name = "parallelTest", parallel = true)
    public Object[][] getMarketCapRange() {
        return new Object[][] {
            { range(0, 50) },
            { range(50, 100) },
            { range(100, 1000) },
            { range(1000, 10000) },
            { range(10000, 100000) },
            { range(100000, 1000000) },
            { range(1000000, 0) }
        };
    }

    private static HashMap<String, Integer> range(int from, int to) {
        HashMap<String, Integer> result = new HashMap<>();
        result.put("Range1", from);
        result.put("Range2", to);
        return result;
    }

    @Test(priority = -1, dataProvider = "parallelTest")
    public static void runTestToFetchStocks(HashMap<String, Integer> range) {
        if (companyAllDataList == null) {
            throw new IllegalStateException("Stock data must be fetched before percentage calculations");
        }
        RestAssuredClass client = new RestAssuredClass();
        ThreadPackage.getInstance().setThreadLocal(client);
        companyPercentageList.add(
            ThreadPackage.getInstance().getThreadLocal().getprecentageChange(
                range.get("Range1"), range.get("Range2"), companyAllDataList, SLAB));
    }

    @Test(priority = 0)
    public void getAllDataAboutCompany() {
        if (companyAllDataList == null) {
            throw new IllegalStateException("No company data available");
        }

        companyFinalData = new ArrayList<>();
        for (HashMap<String, Object> company : companyAllDataList) {
            for (HashMap<String, Double> percentageMap : companyPercentageList) {
                for (String key : percentageMap.keySet()) {
                    if (company.get("CompanyName") != null && company.get("CompanyName").equals(key)) {
                        HashMap<String, Object> row = new HashMap<>();
                        row.put("Company Name", company.get("CompanyName"));
                        row.put("Company URL", company.get("CompanyURL"));
                        row.put("Company ID", company.get("CompanyID"));
                        row.put("Percentage Change", percentageMap.get(key));
                        companyFinalData.add(row);
                    }
                }
            }
        }
    }

    private static final String CSS = "<style>"
        + "*{font-family:sans-serif;}"
        + ".content-table{border-collapse:collapse;margin:25px 0;font-size:.9em;min-width:400px;overflow:hidden;box-shadow:0 0 20px rgba(0,0,0,.15)}"
        + ".content-table thead tr{background:#009879;color:#fff;text-align:left;font-weight:bold}"
        + ".content-table th,.content-table td{padding:12px 15px;border:1px solid #a9a9a9}"
        + ".content-table tbody tr:nth-of-type(even){background:#f3f3f3}"
        + "</style>";

    public String composeEmailBody() {
        List<String> slabList = Arrays.asList("4.99", "4.98", "5.0", "9.99", "10.0", "19.99", "20.0");

        companyFinalData = companyFinalData.stream()
            .sorted((left, right) -> Double.compare(
                Double.parseDouble(String.valueOf(right.get("Percentage Change"))),
                Double.parseDouble(String.valueOf(left.get("Percentage Change")))))
            .collect(Collectors.toList());

        companyFinalData.forEach(row -> {
            boolean slabMatch = slabList.contains(String.valueOf(row.get("Percentage Change")));
            String color = slabMatch ? " bgcolor=\"#4CAF50\"" : "";
            body += "<tr><td" + color + "><a href=\"https://www.google.com/finance/quote/"
                + row.get("Company ID") + ":BOM?hl=en\">" + row.get("Company Name")
                + "</a></td><td" + color + ">" + row.get("Percentage Change")
                + "</td><td" + color + "><a href=\"" + row.get("Company URL") + "\">"
                + row.get("Company Name") + "</a></td></tr>";
        });

        return CSS + "<html><body><table class='content-table' cellspacing='0'><thead><tr>"
            + "<th>CompanyName</th><th>ChangeInPercentage</th><th>NameBSE</th></tr></thead>"
            + body + "</tbody></table></body></html>";
    }

    @Test(priority = 5)
    public void sendEmail() throws Exception {
        if (!Boolean.parseBoolean(System.getProperty("mail.enabled", "false"))) {
            System.out.println("Email delivery disabled. Set -Dmail.enabled=true to enable it.");
            return;
        }

        String username = System.getenv("STOCK_REPORT_SMTP_USERNAME");
        String password = System.getenv("STOCK_REPORT_SMTP_PASSWORD");
        String to = System.getenv().getOrDefault("STOCK_REPORT_RECIPIENTS", username);

        if (username == null || password == null || username.isBlank() || password.isBlank()) {
            throw new IllegalStateException("SMTP credentials are required when mail is enabled");
        }

        Properties props = new Properties();
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.starttls.enable", "true");
        props.put("mail.smtp.host", System.getenv().getOrDefault("STOCK_REPORT_SMTP_HOST", "smtp.office365.com"));
        props.put("mail.smtp.port", System.getenv().getOrDefault("STOCK_REPORT_SMTP_PORT", "587"));

        Session session = Session.getInstance(props, new javax.mail.Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(username, password);
            }
        });

        try {
            Message message = new MimeMessage(session);
            Multipart multipart = new MimeMultipart("alternative");
            message.setFrom(new InternetAddress(username));
            message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(to));

            MimeBodyPart htmlPart = new MimeBodyPart();
            htmlPart.setContent(composeEmailBody(), "text/html; charset=utf-8");
            multipart.addBodyPart(htmlPart);

            message.setContent(multipart);
            message.setSubject("Daily_StockRun " + new SimpleDateFormat("yyyy-MM-dd-HH-mm").format(new Date()));
            Transport.send(message);
        } catch (MessagingException ex) {
            throw new RuntimeException("Unable to send stock report email", ex);
        }
    }
}
