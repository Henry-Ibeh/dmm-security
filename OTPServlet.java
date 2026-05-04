package edu.wiu.dmmnew;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.Properties;
import java.util.Random;
import javax.mail.*;
import javax.mail.internet.*;

@WebServlet(name = "OTPServlet", urlPatterns = {"/OTPServlet"})
public class OTPServlet extends HttpServlet {

    // ---------------------------------------------------------------
    //  EDIT THESE TWO LINES ONLY
    // ---------------------------------------------------------------
    private static final String SENDER_EMAIL    = "yourgmail@gmail.com";
    private static final String SENDER_PASSWORD = "xxxx xxxx xxxx xxxx";
    // ---------------------------------------------------------------

    private static final int MAX_ATTEMPTS = 3;

    // ------------------------------------------------------------------
    //  GET — show the appropriate page
    // ------------------------------------------------------------------
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.setContentType("text/html;charset=UTF-8");
        HttpSession session = request.getSession();

        // If already authenticated go straight to game
        Boolean auth = (Boolean) session.getAttribute("authenticated");
        if (auth != null && auth) {
            response.sendRedirect("index.html");
            return;
        }

        showPage(response, "", "", false);
    }

    // ------------------------------------------------------------------
    //  POST — handle Send OTP or Verify OTP
    // ------------------------------------------------------------------
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.setContentType("text/html;charset=UTF-8");
        HttpSession session = request.getSession();

        String action = request.getParameter("action");

        // ── Send OTP ──────────────────────────────────────────────────
        if ("send".equals(action)) {
            String email = request.getParameter("email");

            if (email == null || !email.contains("@") || !email.contains(".")) {
                showPage(response, "Please enter a valid email address.", "", false);
                return;
            }

            // Generate OTP and store in session
            String otp = String.format("%06d", new Random().nextInt(1_000_000));
            session.setAttribute("otp",      otp);
            session.setAttribute("email",    email);
            session.setAttribute("attempts", 0);

            boolean sent = sendEmail(otp, email);

            if (sent) {
                showPage(response, "OTP sent to " + email, email, true);
            } else {
                showPage(response, "Failed to send email. Check credentials.", "", false);
            }

        // ── Verify OTP ────────────────────────────────────────────────
        } else if ("verify".equals(action)) {
            String entered    = request.getParameter("otp");
            String savedOTP   = (String)  session.getAttribute("otp");
            String email      = (String)  session.getAttribute("email");
            Integer attempts  = (Integer) session.getAttribute("attempts");

            if (attempts == null) attempts = 0;

            if (entered != null && entered.equals(savedOTP)) {
                // Correct — mark authenticated and go to game
                session.setAttribute("authenticated", true);
                response.sendRedirect("index.html");
            } else {
                attempts++;
                session.setAttribute("attempts", attempts);

                if (attempts >= MAX_ATTEMPTS) {
                    session.invalidate();
                    showPage(response,
                        "Too many failed attempts. Please refresh to try again.",
                        "", false);
                } else {
                    int remaining = MAX_ATTEMPTS - attempts;
                    showPage(response,
                        "Incorrect code. " + remaining + " attempt(s) remaining.",
                        email, true);
                }
            }
        }
    }

    // ------------------------------------------------------------------
    //  Render the HTML page
    // ------------------------------------------------------------------
    private void showPage(HttpServletResponse response,
                          String message,
                          String email,
                          boolean showOTPField) throws IOException {

        boolean isError  = message.startsWith("Incorrect") ||
                           message.startsWith("Failed")    ||
                           message.startsWith("Please")    ||
                           message.startsWith("Too many");
        boolean isSuccess = message.startsWith("OTP sent");

        PrintWriter out = response.getWriter();
        out.println("<!DOCTYPE html>");
        out.println("<html><head><meta charset='UTF-8'>");
        out.println("<title>DMM — Verify Identity</title>");
        out.println("<style>");
        out.println("  * { box-sizing: border-box; margin: 0; padding: 0; }");
        out.println("  body { background: #191919; font-family: 'Segoe UI', sans-serif; display: flex; justify-content: center; align-items: center; height: 100vh; }");
        out.println("  .card { background: #1e1e1e; border-radius: 12px; padding: 40px; width: 420px; box-shadow: 0 8px 32px rgba(0,0,0,0.5); }");
        out.println("  h1 { color: #dc2828; text-align: center; font-size: 26px; margin-bottom: 6px; }");
        out.println("  .sub { color: #888; text-align: center; font-size: 13px; margin-bottom: 28px; }");
        out.println("  label { color: #ccc; font-size: 13px; font-weight: bold; display: block; margin-bottom: 6px; }");
        out.println("  input[type=email], input[type=text] { width: 100%; padding: 12px; background: #2d2d2d; border: 2px solid #444; border-radius: 6px; color: #fff; font-size: 15px; margin-bottom: 14px; }");
        out.println("  input[type=text] { text-align: center; font-size: 22px; font-weight: bold; border-color: #dc2828; letter-spacing: 6px; }");
        out.println("  .btn { width: 100%; padding: 12px; background: #dc2828; color: #fff; border: none; border-radius: 6px; font-size: 15px; font-weight: bold; cursor: pointer; margin-top: 4px; }");
        out.println("  .btn:hover { background: #b91c1c; }");
        out.println("  .btn-resend { background: #3a3a3a; margin-top: 10px; }");
        out.println("  .btn-resend:hover { background: #444; }");
        out.println("  .msg { text-align: center; font-size: 13px; padding: 10px; border-radius: 6px; margin-bottom: 16px; }");
        out.println("  .msg.error   { background: #3b1a1a; color: #f87171; }");
        out.println("  .msg.success { background: #1a3b1a; color: #4ade80; }");
        out.println("  .msg.info    { background: #1a2a3b; color: #93c5fd; }");
        out.println("</style></head><body>");
        out.println("<div class='card'>");
        out.println("  <h1>Dice Monster Melee</h1>");
        out.println("  <p class='sub'>Enter your email to receive an access code</p>");

        // Message banner
        if (!message.isEmpty()) {
            String cls = isError ? "error" : isSuccess ? "success" : "info";
            out.println("  <div class='msg " + cls + "'>" + message + "</div>");
        }

        // Send OTP form
        if (!showOTPField) {
            out.println("  <form method='post' action='OTPServlet'>");
            out.println("    <input type='hidden' name='action' value='send'>");
            out.println("    <label>Email Address:</label>");
            out.println("    <input type='email' name='email' placeholder='you@example.com' required>");
            out.println("    <button class='btn' type='submit'>Send OTP</button>");
            out.println("  </form>");
        } else {
            // Verify OTP form
            out.println("  <form method='post' action='OTPServlet'>");
            out.println("    <input type='hidden' name='action' value='verify'>");
            out.println("    <label>Enter 6-digit OTP sent to " + email + ":</label>");
            out.println("    <input type='text' name='otp' maxlength='6' placeholder='------' required autofocus>");
            out.println("    <button class='btn' type='submit'>Verify</button>");
            out.println("  </form>");
            // Resend form
            out.println("  <form method='post' action='OTPServlet'>");
            out.println("    <input type='hidden' name='action' value='send'>");
            out.println("    <input type='hidden' name='email' value='" + email + "'>");
            out.println("    <button class='btn btn-resend' type='submit'>Resend OTP</button>");
            out.println("  </form>");
        }

        out.println("</div></body></html>");
    }

    // ------------------------------------------------------------------
    //  Gmail SMTP send
    // ------------------------------------------------------------------
    private boolean sendEmail(String otp, String recipientEmail) {
        Properties props = new Properties();
        props.put("mail.smtp.auth",            "true");
        props.put("mail.smtp.starttls.enable", "true");
        props.put("mail.smtp.host",            "smtp.gmail.com");
        props.put("mail.smtp.port",            "587");

        Session session = Session.getInstance(props, new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(SENDER_EMAIL, SENDER_PASSWORD);
            }
        });

        try {
            Message msg = new MimeMessage(session);
            msg.setFrom(new InternetAddress(SENDER_EMAIL));
            msg.setRecipients(Message.RecipientType.TO, InternetAddress.parse(recipientEmail));
            msg.setSubject("DMM — Your One-Time Password");
            msg.setText(
                "Your Dice Monster Melee access code is:\n\n"
                + "        " + otp + "\n\n"
                + "This code expires once used. Do not share it.\n"
                + "If you did not request this, ignore this email."
            );
            Transport.send(msg);
            return true;
        } catch (MessagingException ex) {
            ex.printStackTrace();
            return false;
        }
    }
}
