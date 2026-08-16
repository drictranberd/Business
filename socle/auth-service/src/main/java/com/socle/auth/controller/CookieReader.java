package com.socle.auth.controller;

import com.socle.auth.config.SessionCookie;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

/** Extrait le jeton de session du cookie, dont le nom est configurable. */
@Component
public class CookieReader {

    private final SessionCookie sessionCookie;

    public CookieReader(SessionCookie sessionCookie) {
        this.sessionCookie = sessionCookie;
    }

    public String token(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (sessionCookie.name().equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }
}
