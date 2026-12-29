/*
 * Copyright (c) 2002-2026, City of Paris
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * are met:
 *
 *  1. Redistributions of source code must retain the above copyright notice
 *     and the following disclaimer.
 *
 *  2. Redistributions in binary form must reproduce the above copyright notice
 *     and the following disclaimer in the documentation and/or other materials
 *     provided with the distribution.
 *
 *  3. Neither the name of 'Mairie de Paris' nor 'Lutece' nor the names of its
 *     contributors may be used to endorse or promote products derived from
 *     this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDERS OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 *
 * License 1.0
 */
package fr.paris.lutece.portal.service.security;

import java.util.regex.Pattern;

import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import fr.paris.lutece.portal.service.util.LoggedName;
import fr.paris.lutece.util.http.RefusalLineLimit;
import fr.paris.lutece.util.http.SecurityUtil;
import jakarta.servlet.http.HttpServletRequest;

/**
 * Writes the requests that the site refuses (login, security token, limit of requests, access to a page, a file or a resource) in the log of
 * <code>lutece.security</code>, one WARN line for each refusal, always in the same form:
 *
 * <pre>
 * Request refused: event=login.failed reason=invalid_credentials account=- ip=203.0.113.7 target=AdminLogin
 * </pre>
 *
 * The keys and their order never change, and a value that is not known is <code>-</code>, so that a tool can count the refusals by event or by address.
 * <ul>
 * <li>event and reason: constants, never a text of the request nor the message of an exception;</li>
 * <li>account: the account of the session: the access code of an administrator, the identifier of a user of the front office. Never what is typed in a login
 * form: a password or an e-mail address may be typed there by mistake;</li>
 * <li>ip: the address of the client given by {@link SecurityUtil#getRealIp(HttpServletRequest)}. Behind a reverse proxy it is the address of the proxy, unless
 * the server handles the address (<code>remoteIp</code> of Open Liberty) or <code>lutece.security.trustedProxies</code> is set. It is a personal data: it is
 * written here only, never in the lines of the errors;</li>
 * <li>target: what was requested: a page, an action, a file store provider, an id.</li>
 * </ul>
 * One refusal gives one line: the code that refuses writes it, the code that receives the exception does not write it again.
 * <p>
 * The lines of each event are limited to <code>lutece.security.refusalLog.maxPerMinute</code> in one minute: see {@link RefusalLineLimit}.
 *
 * @since 8.1.1
 */
public final class SecurityRefusalLog
{
    /** A login that failed */
    public static final String EVENT_LOGIN_FAILED = "login.failed";
    /** A session ended before its time by the site */
    public static final String EVENT_SESSION_ENDED = "session.ended";
    /** A forgotten password or access code request that sends nothing */
    public static final String EVENT_FORGOTTEN_REFUSED = "forgotten.refused";
    /** A request with a missing or invalid security token */
    public static final String EVENT_TOKEN_REFUSED = "token.refused";
    /** Too many requests of the same client */
    public static final String EVENT_LIMIT_REACHED = "limit.reached";
    /** A page, an action or a resource that is not allowed to the user */
    public static final String EVENT_ACCESS_DENIED = "access.denied";
    /** A file that is not given */
    public static final String EVENT_FILE_DENIED = "file.denied";

    public static final String REASON_INVALID_CREDENTIALS = "invalid_credentials";
    public static final String REASON_ACCOUNT_LOCKED = "account_locked";
    public static final String REASON_ACCOUNT_NOT_ACTIVE = "account_not_active";
    public static final String REASON_ACCOUNT_CHANGED = "account_changed";
    public static final String REASON_LOGIN_REFUSED = "login_refused";
    public static final String REASON_UNKNOWN_ACCOUNT = "unknown_account";
    public static final String REASON_INVALID_TOKEN = "invalid_token";
    public static final String REASON_TOO_MANY_REQUESTS = "too_many_requests";
    public static final String REASON_NOT_ALLOWED = "not_allowed";
    public static final String REASON_EXPIRED_LINK = "expired_link";
    public static final String REASON_BACK_OFFICE_LINK = "back_office_link";

    /** Message of the exceptions thrown on an invalid security token */
    private static final String MESSAGE_INVALID_TOKEN = "Invalid security token";
    private static final String NO_VALUE = "-";
    private static final String INVALID_IP = "invalid";
    private static final String AUTHENTICATED = "known_account";
    /**
     * Attribute of the request where an authentication module gives the reason of the login it refuses, when the exception it throws does not tell it: one of the
     * constants of this class
     */
    public static final String ATTRIBUTE_LOGIN_REASON = "lutece.security.loginRefusalReason";
    private static final int MAX_LENGTH = 200;
    private static final Pattern PATTERN_IP = Pattern.compile( "[0-9A-Fa-f.:]{2,45}(%[A-Za-z0-9._-]{1,20})?" );
    private static final Pattern PATTERN_FORBIDDEN = Pattern.compile( "[^\\p{L}\\p{N}._:/@#%+,~-]" );
    private static final Logger LOGGER = LogManager.getLogger( "lutece.security" );

    private SecurityRefusalLog( )
    {
    }

    /**
     * Writes a refused request
     *
     * @param strEvent
     *            what is refused: one of the constants of this class, or a constant of the caller in the same form (<code>response.action.denied</code>)
     * @param strReason
     *            why: one of the constants of this class, or a constant of the caller in the same form (<code>unknown_action</code>)
     * @param strAccount
     *            the account of the session, or null; never what the visitor typed
     * @param request
     *            the request, for the address of the client, or null when there is none
     * @param strTarget
     *            what was requested, or null; a name that comes from the request goes through {@link LoggedName#of(String)} first
     */
    public static void log( String strEvent, String strReason, String strAccount, HttpServletRequest request, String strTarget )
    {
        RefusalLineLimit.write( value( strEvent ), level -> LOGGER.log( level, "Request refused: event={} reason={} account={} ip={} target={}", ( ) -> value( strEvent ), ( ) -> value( strReason ),
                ( ) -> value( strAccount ), ( ) -> clientIp( request ), ( ) -> value( strTarget ) ) );
    }

    /**
     * Gives the account to write for the user of the front office signed in on a request. Some authentication modules use the e-mail address of the user as
     * identifier: it is not written.
     *
     * @param request
     *            the request
     * @return the identifier of the user, a fixed text when it is not a plain identifier, or null when nobody is signed in
     */
    public static String frontOfficeAccount( HttpServletRequest request )
    {
        LuteceUser user = SecurityService.isAuthenticationEnable( ) ? SecurityService.getInstance( ).getRegisteredUser( request ) : null;

        if ( user == null )
        {
            return null;
        }

        String strName = user.getName( );
        return ( strName != null ) && strName.equals( LoggedName.of( strName ) ) ? strName : AUTHENTICATED;
    }

    /**
     * Tells whether a refusal is the one of a security token: the beans throw the same exception for a token and for an access that is not allowed
     *
     * @param refusal
     *            the exception
     * @return true for an invalid security token
     */
    public static boolean isInvalidToken( Throwable refusal )
    {
        return ( refusal != null ) && MESSAGE_INVALID_TOKEN.equals( refusal.getMessage( ) );
    }

    /**
     * @param strValue
     *            a value
     * @return the value in one word, so that the line keeps its form: no space, no line break, a limited length
     */
    static String value( String strValue )
    {
        if ( StringUtils.isBlank( strValue ) )
        {
            return NO_VALUE;
        }

        String strWord = PATTERN_FORBIDDEN.matcher( strValue.strip( ).replace( ' ', '_' ) ).replaceAll( "?" );
        return StringUtils.left( strWord, MAX_LENGTH );
    }

    private static String clientIp( HttpServletRequest request )
    {
        String strIp = ( request == null ) ? null : SecurityUtil.getRealIp( request );

        if ( StringUtils.isBlank( strIp ) )
        {
            return NO_VALUE;
        }

        return PATTERN_IP.matcher( strIp ).matches( ) ? strIp : INVALID_IP;
    }
}
