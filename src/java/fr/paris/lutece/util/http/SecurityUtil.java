/*
 * Copyright (c) 2002-2025, City of Paris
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
package fr.paris.lutece.util.http;

import java.io.UnsupportedEncodingException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.Locale;
import java.util.regex.Pattern;

import javax.servlet.http.HttpServletRequest;

import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.util.AntPathMatcher;

import fr.paris.lutece.portal.service.util.AppPathService;
import fr.paris.lutece.portal.service.util.AppPropertiesService;
import fr.paris.lutece.portal.web.LocalVariables;
import fr.paris.lutece.util.string.StringUtil;

/**
 * Security utils
 *
 */
public final class SecurityUtil
{
    private static final String LOGGER_NAME = "lutece.security.http";
    private static final String CONSTANT_HTTP_HEADER_X_FORWARDED_FOR = "X-Forwarded-For";
    private static final String PATTERN_IP_ADDRESS = "^([0-9]{1,3}\\.){3}[0-9]{1,3}$";
    private static final String CONSTANT_COMMA = ",";
    private static final String [ ] XXE_TERMS = {
            "!DOCTYPE", "!ELEMENT", "!ENTITY"
    };
    private static final String [ ] PATH_MANIPULATION = {
            "..", "/", "\\"
    };

    public static final String PROPERTY_REDIRECT_URL_SAFE_PATTERNS = "lutece.security.redirectUrlSafePatterns";
    public static final String PROPERTY_REDIRECT_URL_BLOCKED_SCHEMES = "lutece.security.redirectUrlBlockedSchemes";
    public static final String PROPERTY_REDIRECT_URL_BLOCKED_CHARACTERS_PATTERNS = "lutece.security.redirectUrlBlockedCharactersPatterns";
    private static final String CONSTANT_SLASH = "/";
    private static final String CONSTANT_DOUBLE_SLASH = "//";
    private static final char CHAR_BACKSLASH = '\\';
    private static final char CHAR_COLON = ':';
    private static final String URL_FIRST_SEGMENT_DELIMITERS = "/?#";
    private static final String URL_PATH_END_DELIMITERS = "?#";
    private static final char CHAR_PERCENT = '%';
    private static final int MAX_URL_DECODING_PASSES = 3;
    private static final String SCHEME_HTTP = "http";
    private static final String SCHEME_HTTPS = "https";
    private static final int PORT_HTTP = 80;
    private static final int PORT_HTTPS = 443;
    private static Pattern PATTERN_URL_SAFE ;

    public static final Logger _log = LogManager.getLogger( LOGGER_NAME );

    /**
     * Private Constructor
     */
    private SecurityUtil( )
    {
    }

    /**
     * Scan request parameters to see if there no malicious code.
     *
     * @param request
     *            The HTTP request
     * @return true if all parameters don't contains any special characters
     */
    public static boolean containsCleanParameters( HttpServletRequest request )
    {
        return containsCleanParameters( request, null );
    }

    /**
     * Scan request parameters to see if there no malicious code.
     *
     * @param request
     *            The HTTP request
     * @param strXssCharacters
     *            a String wich contain a list of Xss characters to check in strValue
     * @return true if all parameters don't contains any special characters
     */
    public static boolean containsCleanParameters( HttpServletRequest request, String strXssCharacters )
    {
        String key;
        String [ ] values;
        Enumeration<String> e = request.getParameterNames( );

        while ( e.hasMoreElements( ) )
        {
            key = e.nextElement( );
            values = request.getParameterValues( key );

            int length = values.length;

            for ( int i = 0; i < length; i++ )
            {
                if ( SecurityUtil.containsXssCharacters( request, values [i], strXssCharacters ) || SecurityUtil.containsXssCharacters( request, key, strXssCharacters )  )
                {
                    _log.warn( "SECURITY WARNING : INVALID REQUEST PARAMETERS {}", ( ) -> dumpRequest( request ) );

                    return false;
                }
            }
        }

        return true;
    }

    /**
     * Checks if a String contains characters that could be used for a cross-site scripting attack.
     *
     * @param request
     *            The HTTP request
     * @param strString
     *            a character String
     * @return true if the String contains illegal characters
     */
    public static boolean containsXssCharacters( HttpServletRequest request, String strString )
    {
        return containsXssCharacters( request, strString, null );
    }

    /**
     * Checks if a String contains characters that could be used for a cross-site scripting attack.
     *
     * @param request
     *            The HTTP request
     * @param strValue
     *            a character String
     * @param strXssCharacters
     *            a String wich contain a list of Xss characters to check in strValue
     * @return true if the String contains illegal characters
     */
    public static boolean containsXssCharacters( HttpServletRequest request, String strValue, String strXssCharacters )
    {
        boolean bContains = ( strXssCharacters == null ) ? StringUtil.containsXssCharacters( strValue )
                : StringUtil.containsXssCharacters( strValue, strXssCharacters );

        if ( bContains )
        {
            _log.warn( "SECURITY WARNING : XSS CHARACTERS DETECTED {}", ( ) -> dumpRequest( request ) );
        }

        return bContains;
    }

    /**
     * Check if the value contains terms used for XML External Entity Injection
     * 
     * @param strValue
     *            The value
     * @return true if
     */
    public static boolean containsXmlExternalEntityInjectionTerms( String strValue )
    {
        for ( String strTerm : XXE_TERMS )
        {
            if ( StringUtils.indexOfIgnoreCase( strValue, strTerm ) >= 0 )
            {
                _log.warn( "SECURITY WARNING : XXE TERMS DETECTED : {}", ( ) -> dumpRequest( LocalVariables.getRequest( ) ) );
                return true;
            }
        }
        return false;
    }

    /**
     * Check if the value contains characters used for Path Manipulation
     * 
     * @param request
     *            The Http request
     * @param strValue
     *            The value
     * @return true if
     */
    public static boolean containsPathManipulationChars( HttpServletRequest request, String strValue )
    {
        for ( String strTerm : PATH_MANIPULATION )
        {
            if ( strValue.contains( strTerm ) )
            {
                _log.warn( "SECURITY WARNING : PATH_MANIPULATION DETECTED : {}", ( ) -> dumpRequest( request ) );
                return true;
            }
        }
        return false;
    }

    /**
     * Dump all request info
     * 
     * @param request
     *            The HTTP request
     * @return A report containing all request info
     */
    public static String dumpRequest( HttpServletRequest request )
    {
        StringBuilder sbDump = new StringBuilder( "\r\n Request Dump : \r\n" );
        if ( request != null )
        {
            dumpTitle( sbDump, "Request variables" );
            dumpVariables( sbDump, request );
            dumpTitle( sbDump, "Request parameters" );
            dumpParameters( sbDump, request );
            dumpTitle( sbDump, "Request headers" );
            dumpHeaders( sbDump, request );
        }
        else
        {
            sbDump.append( "no request provided." );
        }

        return sbDump.toString( );
    }

    /**
     * Get the IP of the user from a request. If the user is behind an apache server, return the ip of the user instead of the ip of the server.
     * 
     * @param request
     *            The request
     * @return The IP of the user that made the request
     */
    public static String getRealIp( HttpServletRequest request )
    {
        String strIPAddress = request.getHeader( CONSTANT_HTTP_HEADER_X_FORWARDED_FOR );

        if ( strIPAddress != null )
        {
            while ( !strIPAddress.matches( PATTERN_IP_ADDRESS ) && strIPAddress.contains( CONSTANT_COMMA ) )
            {
                String strIpForwarded = strIPAddress.substring( 0, strIPAddress.indexOf( CONSTANT_COMMA ) );
                strIPAddress = strIPAddress.substring( strIPAddress.indexOf( CONSTANT_COMMA ) ).replaceFirst( CONSTANT_COMMA, StringUtils.EMPTY ).trim( );

                if ( ( strIpForwarded != null ) && strIpForwarded.matches( PATTERN_IP_ADDRESS ) )
                {
                    strIPAddress = strIpForwarded;
                }
            }

            if ( !strIPAddress.matches( PATTERN_IP_ADDRESS ) )
            {
                strIPAddress = request.getRemoteAddr( );
            }
        }
        else
        {
            strIPAddress = request.getRemoteAddr( );
        }

        return strIPAddress;
    }

    /**
     * Validate a forward URL to avoid open redirect with url safe patterns found in properties
     * 
     * @see SecurityUtil#isInternalRedirectUrlSafe(java.lang.String, javax.servlet.http.HttpServletRequest, java.lang.String)
     * 
     * @param strUrl
     * @param request
     * @return true if valid
     */
    public static boolean isInternalRedirectUrlSafe( String strUrl, HttpServletRequest request )
    {
        String strAntPathMatcherPatternsValues = AppPropertiesService.getProperty( SecurityUtil.PROPERTY_REDIRECT_URL_SAFE_PATTERNS );

        return isInternalRedirectUrlSafe( strUrl, request, strAntPathMatcherPatternsValues );
    }

    /**
     * Validate an internal redirect URL to avoid internal open redirect. (Use this function only if the use of internal url redirect keys is not possible. For
     * external url redirection control, use the plugin plugin-verifybackurl)
     * <p>
     * The URL is accepted by construction, never because it escapes a deny list:
     * </p>
     * <ul>
     * <li>a blank URL is accepted (it is not a valid redirect URL, but it is not unsafe);</li>
     * <li>a URL starting with a white space, or containing anywhere a control character (below 0x20, 0x7F to 0x9F) or a backslash is refused: browsers
     * remove tabs and new lines and read <code>\</code> as <code>/</code>;</li>
     * <li>a relative URL (no <code>:</code> before the first <code>/</code>, <code>?</code> or <code>#</code>, and not starting with <code>//</code>) is
     * accepted: <code>Portal.jsp?page=x</code>, <code>jsp/admin/AdminMenu.jsp</code>, <code>/myapp/jsp/site/Portal.jsp</code>, <code>../x</code>,
     * <code>?page=x</code>, <code>#anchor</code>, <code>?time=12:30</code>. A URL is never accepted because of its decoded value; as a defense in depth for
     * the callers that percent-decode the URL after this check, a relative URL is also refused if its path (before <code>?</code> and <code>#</code>),
     * percent-decoded until it is stable (at most 3 passes), starts with <code>//</code> or a white space, contains a backslash or a control character, or
     * has a scheme (e.g. <code>%2F%2Fevil.com</code>, <code>%5C%2F%5C%2Fevil.com</code>, <code>%252F%252Fevil.com</code>,
     * <code>HtTpS%3A%2F%2Fevil.com</code>), or if it has an invalid percent sequence;</li>
     * <li>any other URL must be parsed by {@link java.net.URI} (a parsing error refuses it) as an <code>http</code> or <code>https</code> URL without user
     * information, with a host. It is accepted if its scheme and host (case-insensitive) and its port (the default port of the scheme when absent) are those
     * of the base URL of the application and its normalized path is under the context path, or if its components (scheme, host, port and path, without the
     * query string nor the fragment) match one of the AntPathMatcher patterns;</li>
     * <li><code>lutece.security.redirectUrlBlockedSchemes</code> (case-insensitive) and <code>lutece.security.redirectUrlBlockedCharactersPatterns</code>
     * only refuse relative URLs in addition: they never accept a URL.</li>
     * </ul>
     * <p>
     * Example with a base url "https://lutece.fr/myapp/" : valid : jsp/site/Portal.jsp , /myapp/jsp/site/Portal.jsp , Another.jsp ,
     * https://lutece.fr/myapp/jsp/site/Portal.jsp , https://LUTECE.fr:443/myapp/ ; invalid : http://anothersite.com , HTTPS:anothersite.com ,
     * //anothersite.com , \\anothersite.com , /&lt;TAB&gt;/anothersite.com , JavaScript:alert(1) , https://lutece.fr@anothersite.com/ , file://my.txt ,
     * ...
     * </p>
     * 
     * @param strUrl
     *            the Url to validate
     * @param request
     *            the current request (containing the baseUrl)
     * @param strAntPathMatcherPatterns
     *            a comma separated list of AntPathMatcher patterns, as "http://**.lutece.com/**,https://**.lutece.com/**", applied to the scheme, host,
     *            port and path of the URL (never to its query string nor its fragment)
     * @return true if valid
     */
    public static boolean isInternalRedirectUrlSafe( String strUrl, HttpServletRequest request, String strAntPathMatcherPatterns )
    {
        if ( StringUtils.isBlank( strUrl ) )
        {
            return true; // this is not a valid redirect Url, but it is not unsafe
        }

        if ( !containsRedirectForbiddenCharacter( strUrl ) )
        {
            if ( isRelativeRedirectUrl( strUrl ) )
            {
                if ( !isDecodedPathUnsafe( strUrl ) && !isRedirectUrlBlockedByConfiguration( strUrl ) )
                {
                    return true;
                }
            }
            else
            {
                URI uri = parseAbsoluteHttpUrl( strUrl );

                if ( uri != null && ( isSameApplication( uri, AppPathService.getBaseUrl( request ) )
                        || matchesRedirectUrlPatterns( uri, strAntPathMatcherPatterns ) ) )
                {
                    return true;
                }
            }
        }

        // the Url does not match the allowed patterns
        _log.warn( "SECURITY WARNING : OPEN_REDIRECT DETECTED : {} {}", ( ) -> logForgingProtect( neutralizeControlCharactersForLog( strUrl ) ),
                ( ) -> dumpRequest( request ) );

        return false;
    }

    /**
     * Prepares a refused redirect URL for the log: the URL may contain the control characters that made it refused, and logForgingProtect of 7.x only
     * marks the line feeds. CR, LF and CRLF are normalized to a single LF (marked as user data by logForgingProtect) and every other control character
     * is replaced by '?', so that the logged value can neither forge nor rewrite a log line.
     *
     * @param strUrl
     *            the original URL
     * @return the URL without control character other than LF
     */
    private static String neutralizeControlCharactersForLog( String strUrl )
    {
        String strNormalized = strUrl.replaceAll( "\r\n?", "\n" );
        StringBuilder sbNeutralized = new StringBuilder( strNormalized.length( ) );

        for ( int i = 0; i < strNormalized.length( ); i++ )
        {
            char c = strNormalized.charAt( i );

            sbNeutralized.append( ( c == '\n' || !Character.isISOControl( c ) ) ? c : '?' );
        }

        return sbNeutralized.toString( );
    }

    /**
     * Defense in depth for the callers that percent-decode the URL after the check: percent-decodes the path of a relative URL (before the first '?' or
     * '#'; a URL nested in the query string, as <code>?back=https%3A%2F%2Fsite</code>, is not concerned) until it is stable, at most
     * {@value #MAX_URL_DECODING_PASSES} passes, and tells whether any decoded stage would not be accepted as a relative URL. The decoded value is only
     * used for this check: it is never returned nor logged. A '+' is kept as is (it is not a space in a path).
     *
     * @param strUrl
     *            the relative URL, without control character nor backslash
     * @return true if a decoded stage of the path starts with a white space or with '//', contains a control character or a backslash, or has a scheme;
     *         or if the path has an invalid percent sequence or is still encoded after {@value #MAX_URL_DECODING_PASSES} passes
     */
    private static boolean isDecodedPathUnsafe( String strUrl )
    {
        int nEndOfPath = StringUtils.indexOfAny( strUrl, URL_PATH_END_DELIMITERS );
        String strCurrent = ( nEndOfPath < 0 ) ? strUrl : strUrl.substring( 0, nEndOfPath );

        for ( int nPass = 0; nPass <= MAX_URL_DECODING_PASSES; nPass++ )
        {
            if ( strCurrent.indexOf( CHAR_PERCENT ) < 0 )
            {
                return false;
            }

            String strDecoded;

            try
            {
                strDecoded = URLDecoder.decode( strCurrent.replace( "+", "%2B" ), StandardCharsets.UTF_8.name( ) );
            }
            catch( IllegalArgumentException | UnsupportedEncodingException e )
            {
                return true; // invalid percent sequence (%zz, trailing %): refused
            }

            if ( strDecoded.equals( strCurrent ) )
            {
                return false;
            }
            if ( nPass == MAX_URL_DECODING_PASSES )
            {
                return true; // still encoded after the allowed passes
            }
            if ( strDecoded.isEmpty( ) || containsRedirectForbiddenCharacter( strDecoded ) || !isRelativeRedirectUrl( strDecoded ) )
            {
                return true;
            }
            strCurrent = strDecoded;
        }

        return true;
    }

    /**
     * Tells whether a URL starts with a white space or contains a character that browsers remove or rewrite (control characters, backslash)
     *
     * @param strUrl
     *            the URL
     * @return true if the URL is refused
     */
    private static boolean containsRedirectForbiddenCharacter( String strUrl )
    {
        char cFirst = strUrl.charAt( 0 );

        if ( Character.isWhitespace( cFirst ) || Character.isSpaceChar( cFirst ) )
        {
            return true;
        }

        for ( int i = 0; i < strUrl.length( ); i++ )
        {
            char c = strUrl.charAt( i );

            if ( c == CHAR_BACKSLASH || Character.isISOControl( c ) )
            {
                return true;
            }
        }

        return false;
    }

    /**
     * Tells whether a URL is a relative reference resolved on the same host: no scheme (no ':' before the first '/', '?' or '#') and not a network-path
     * reference (starting with '//')
     *
     * @param strUrl
     *            the URL, without control character nor backslash
     * @return true if the URL is a relative reference on the same host
     */
    private static boolean isRelativeRedirectUrl( String strUrl )
    {
        if ( strUrl.startsWith( CONSTANT_DOUBLE_SLASH ) )
        {
            return false;
        }

        int nEndOfFirstSegment = StringUtils.indexOfAny( strUrl, URL_FIRST_SEGMENT_DELIMITERS );
        String strFirstSegment = ( nEndOfFirstSegment < 0 ) ? strUrl : strUrl.substring( 0, nEndOfFirstSegment );

        return strFirstSegment.indexOf( CHAR_COLON ) < 0;
    }

    /**
     * Parses an absolute http(s) URL
     *
     * @param strUrl
     *            the URL
     * @return the URI, or null if the URL cannot be parsed, is not an http or https URL, has user information or has no host
     */
    private static URI parseAbsoluteHttpUrl( String strUrl )
    {
        URI uri;

        try
        {
            uri = new URI( strUrl );
        }
        catch( URISyntaxException e )
        {
            return null;
        }

        String strScheme = uri.getScheme( );

        if ( strScheme == null || !( SCHEME_HTTP.equalsIgnoreCase( strScheme ) || SCHEME_HTTPS.equalsIgnoreCase( strScheme ) ) || uri.isOpaque( )
                || uri.getRawUserInfo( ) != null || StringUtils.isEmpty( uri.getHost( ) ) )
        {
            return null;
        }

        return uri;
    }

    /**
     * Gets the port of a URI, the default port of its scheme when it has no port
     *
     * @param uri
     *            an http or https URI
     * @return the port
     */
    private static int getPortOrDefault( URI uri )
    {
        if ( uri.getPort( ) != -1 )
        {
            return uri.getPort( );
        }

        return SCHEME_HTTPS.equalsIgnoreCase( uri.getScheme( ) ) ? PORT_HTTPS : PORT_HTTP;
    }

    /**
     * Compares the components of a URL with those of the base URL of the application
     *
     * @param uri
     *            the parsed URL (http or https, with a host, without user information)
     * @param strBaseUrl
     *            the base URL of the application
     * @return true if the scheme, host and port are those of the base URL and the normalized path is under its context path
     */
    private static boolean isSameApplication( URI uri, String strBaseUrl )
    {
        URI uriBase = parseAbsoluteHttpUrl( strBaseUrl );

        if ( uriBase == null )
        {
            return false;
        }

        String strBasePath = StringUtils.defaultIfEmpty( uriBase.normalize( ).getRawPath( ), CONSTANT_SLASH );
        if ( !strBasePath.endsWith( CONSTANT_SLASH ) )
        {
            strBasePath += CONSTANT_SLASH;
        }
        String strPath = StringUtils.defaultIfEmpty( uri.normalize( ).getRawPath( ), CONSTANT_SLASH );

        return uri.getScheme( ).equalsIgnoreCase( uriBase.getScheme( ) ) && uri.getHost( ).equalsIgnoreCase( uriBase.getHost( ) )
                && getPortOrDefault( uri ) == getPortOrDefault( uriBase )
                && ( strPath + CONSTANT_SLASH ).startsWith( strBasePath ) && !strPath.contains( "/../" ) && !strPath.startsWith( "/.." );
    }

    /**
     * Applies the optional restrictions of the configuration to a relative URL (blocked schemes, case-insensitive, and blocked characters patterns)
     *
     * @param strUrl
     *            the URL
     * @return true if the configuration refuses this URL
     */
    private static boolean isRedirectUrlBlockedByConfiguration( String strUrl )
    {
        String strRedirecUrlBlockedCharactersPatterns = AppPropertiesService.getProperty( PROPERTY_REDIRECT_URL_BLOCKED_CHARACTERS_PATTERNS );

        if ( StringUtils.isNotEmpty( strRedirecUrlBlockedCharactersPatterns ) )
        {
            if ( PATTERN_URL_SAFE == null )
            {
                PATTERN_URL_SAFE = Pattern.compile( strRedirecUrlBlockedCharactersPatterns );
            }
            if ( PATTERN_URL_SAFE.matcher( strUrl ).find( ) )
            {
                return true;
            }
        }

        String strRedirecUrlBlockedSchemes = AppPropertiesService.getProperty( PROPERTY_REDIRECT_URL_BLOCKED_SCHEMES );

        if ( StringUtils.isNotEmpty( strRedirecUrlBlockedSchemes ) )
        {
            String strLowerCaseUrl = strUrl.toLowerCase( Locale.ROOT );

            return Arrays.stream( strRedirecUrlBlockedSchemes.split( CONSTANT_COMMA ) ).map( String::trim ).filter( StringUtils::isNotEmpty )
                    .anyMatch( strScheme -> strLowerCaseUrl.startsWith( strScheme.toLowerCase( Locale.ROOT ) ) );
        }

        return false;
    }

    /**
     * Tells whether the components of a URL match one of the AntPathMatcher patterns. The pattern is applied to scheme://host[:port]/path, rebuilt from the
     * parsed URL (lower-case scheme and host, default port left out), so that the query string, the fragment or the user information cannot fake the host.
     *
     * @param uri
     *            the parsed URL (http or https, with a host, without user information)
     * @param strAntPathMatcherPatterns
     *            a comma separated list of AntPathMatcher patterns
     * @return true if the URL matches one of the patterns
     */
    private static boolean matchesRedirectUrlPatterns( URI uri, String strAntPathMatcherPatterns )
    {
        if ( StringUtils.isBlank( strAntPathMatcherPatterns ) )
        {
            return false;
        }

        String strScheme = uri.getScheme( ).toLowerCase( Locale.ROOT );
        StringBuilder sbUrl = new StringBuilder( strScheme ).append( "://" ).append( uri.getHost( ).toLowerCase( Locale.ROOT ) );
        int nPort = getPortOrDefault( uri );

        if ( nPort != ( SCHEME_HTTPS.equals( strScheme ) ? PORT_HTTPS : PORT_HTTP ) )
        {
            sbUrl.append( CHAR_COLON ).append( nPort );
        }
        sbUrl.append( StringUtils.defaultIfEmpty( uri.normalize( ).getRawPath( ), CONSTANT_SLASH ) );

        String strUrl = sbUrl.toString( );
        AntPathMatcher pathMatcher = new AntPathMatcher( );

        for ( String pattern : strAntPathMatcherPatterns.split( CONSTANT_COMMA ) )
        {
            if ( StringUtils.isNotBlank( pattern ) && pathMatcher.match( pattern.trim( ), strUrl ) )
            {
                return true;
            }
        }

        return false;
    }

    /**
     * Identify user data saved in log files to prevent Log Forging attacks
     * 
     * @param strUserInputData
     *            User Input Data
     * @return The User Data to log
     */
    public static String logForgingProtect( String strUserInputData )
    {
        int nCharCount = strUserInputData.length( );
        int nLineCount = StringUtils.countMatches( strUserInputData, "\n" );
        String strPrefixedLines = strUserInputData.replace( "\n", "\n** " );
        return "\n** USER INPUT DATA : BEGIN (" + nLineCount + " lines and " + nCharCount + " chars) ** \n" + strPrefixedLines + "\n** USER INPUT DATA : END\n";
    }

    /**
     * Write a title into the dump stringbuffer
     * 
     * @param sbDump
     *            The dump stringbuffer
     * @param strTitle
     *            The title
     */
    private static void dumpTitle( StringBuilder sbDump, String strTitle )
    {
        sbDump.append( "** " );
        sbDump.append( strTitle );
        sbDump.append( "  **\r\n" );
    }

    /**
     * Write request variables into the dump stringbuffer
     * 
     * @param sb
     *            The dump stringbuffer
     * @param request
     *            The HTTP request
     */
    private static void dumpVariables( StringBuilder sb, HttpServletRequest request )
    {
        dumpVariable( sb, "AUTH_TYPE", request.getAuthType( ) );
        dumpVariable( sb, "REQUEST_METHOD", request.getMethod( ) );
        dumpVariable( sb, "PATH_INFO", request.getPathInfo( ) );
        dumpVariable( sb, "PATH_TRANSLATED", request.getPathTranslated( ) );
        dumpVariable( sb, "QUERY_STRING", request.getQueryString( ) );
        dumpVariable( sb, "REQUEST_URI", request.getRequestURI( ) );
        dumpVariable( sb, "SCRIPT_NAME", request.getServletPath( ) );
        dumpVariable( sb, "LOCAL_ADDR", request.getLocalAddr( ) );
        dumpVariable( sb, "SERVER_PROTOCOL", request.getProtocol( ) );
        dumpVariable( sb, "REMOTE_ADDR", request.getRemoteAddr( ) );
        dumpVariable( sb, "REMOTE_HOST", request.getRemoteHost( ) );
        dumpVariable( sb, "HTTPS", request.getScheme( ) );
        dumpVariable( sb, "SERVER_NAME", request.getServerName( ) );
        dumpVariable( sb, "SERVER_PORT", String.valueOf( request.getServerPort( ) ) );
    }

    /**
     * Write request headers infos into the dump stringbuffer
     * 
     * @param sb
     *            The dump stringbuffer
     * @param request
     *            The HTTP request
     */
    private static void dumpHeaders( StringBuilder sb, HttpServletRequest request )
    {
        Enumeration<String> values;
        String key;
        Enumeration<String> headers = request.getHeaderNames( );

        while ( headers.hasMoreElements( ) )
        {
            key = headers.nextElement( );
            values = request.getHeaders( key );

            while ( values.hasMoreElements( ) )
            {
                dumpVariable( sb, key, values.nextElement( ) );
            }
        }
    }

    /**
     * Write request parameters infos into the dump stringbuffer
     * 
     * @param sb
     *            The dump stringbuffer
     * @param request
     *            The HTTP request
     */
    private static void dumpParameters( StringBuilder sb, HttpServletRequest request )
    {
        String key;
        String [ ] values;

        Enumeration<String> e = request.getParameterNames( );

        while ( e.hasMoreElements( ) )
        {
            key = e.nextElement( );
            values = request.getParameterValues( key );

            int length = values.length;

            for ( int i = 0; i < length; i++ )
            {
                dumpVariable( sb, key, values [i] );
            }
        }
    }

    /**
     * Write name / value infos into the dump stringbuffer
     * 
     * @param sb
     *            The dump string buffer
     * @param strName
     *            The info name
     * @param strValue
     *            The info value
     */
    private static void dumpVariable( StringBuilder sb, String strName, String strValue )
    {
        sb.append( strName );
        sb.append( " : \"" );
        sb.append( strValue );
        sb.append( "\"\r\n" );
    }
}
