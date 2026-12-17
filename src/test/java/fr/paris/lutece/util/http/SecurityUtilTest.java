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

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import org.apache.commons.fileupload.FileItem;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.Appender;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;
import org.junit.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import fr.paris.lutece.portal.service.util.AppPathService;
import fr.paris.lutece.portal.web.upload.MultipartHttpServletRequest;
import fr.paris.lutece.test.LuteceTestCase;

/**
 *
 */
public class SecurityUtilTest extends LuteceTestCase
{
    /**
     * Test of containsCleanParameters method, of class SecurityUtil.
     */
    @Test
    public void testContainsCleanParameters( )
    {
        System.out.println( "containsCleanParameters" );

        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( "param1", "AZ" );
        request.setParameter( "param2", "09" );
        request.setParameter( "param3", "az" );
        request.setParameter( "param4", "/" );

        assertTrue( SecurityUtil.containsCleanParameters( request ) );

        request.setParameter( "param4", "%" );
        assertTrue( SecurityUtil.containsCleanParameters( request ) );
        request.setParameter( "param4", ">" );
        assertFalse( SecurityUtil.containsCleanParameters( request ) );
        request.setParameter( "param4", "<" );
        assertFalse( SecurityUtil.containsCleanParameters( request ) );
        request.setParameter( "param4", "#" );
        assertFalse( SecurityUtil.containsCleanParameters( request ) );
        request.setParameter( "param4", "\"" );
        assertFalse( SecurityUtil.containsCleanParameters( request ) );
        request.setParameter( "param4", ";" );
        assertTrue( SecurityUtil.containsCleanParameters( request ) );
        request.setParameter( "param4", "&" );
        assertTrue( SecurityUtil.containsCleanParameters( request ) );
        request.setParameter( "param4", "[" );
        assertTrue( SecurityUtil.containsCleanParameters( request ) );
        request.setParameter( "param4", "]" );
        assertTrue( SecurityUtil.containsCleanParameters( request ) );
        request.setParameter( "param4", ";" );
        assertTrue( SecurityUtil.containsCleanParameters( request ) );
        request.setParameter( "param4", "{" );
        assertTrue( SecurityUtil.containsCleanParameters( request ) );
        request.setParameter( "param4", "}" );
        assertTrue( SecurityUtil.containsCleanParameters( request ) );
    }

    /**
     * Test of containsCleanParameters method when the request is wrapped as a {@link MultipartHttpServletRequest}.
     * Verifies that XSS characters are detected in the multipart body form-field parameters, which are scanned through
     * the wrapper's own {@code getParameterNames()} / {@code getParameterValues()} methods rather than through the
     * underlying request.
     */
    @Test
    public void testContainsCleanParametersMultipart( )
    {
        System.out.println( "containsCleanParameters - multipart" );

        Map<String, List<FileItem>> emptyFiles = Collections.emptyMap( );

        MockHttpServletRequest underlying = new MockHttpServletRequest( );
        Map<String, String [ ]> bodyParams = new HashMap<>( );
        bodyParams.put( "bodyParam", new String [ ] { "az" } );
        MultipartHttpServletRequest cleanRequest = new MultipartHttpServletRequest( underlying, emptyFiles, bodyParams );
        assertTrue( SecurityUtil.containsCleanParameters( cleanRequest ) );

        MockHttpServletRequest underlyingWithXssBody = new MockHttpServletRequest( );
        Map<String, String [ ]> dirtyBodyParams = new HashMap<>( );
        dirtyBodyParams.put( "bodyParam", new String [ ] { "<script>" } );
        MultipartHttpServletRequest dirtyBodyRequest = new MultipartHttpServletRequest( underlyingWithXssBody, emptyFiles, dirtyBodyParams );
        assertFalse( SecurityUtil.containsCleanParameters( dirtyBodyRequest ) );
    }

    /**
     * Test of isRedirectUrlSafe method, of class SecurityUtil, to avoid open redirect
     */
    @Test
    public void testIsRedirectUrlSafe( )
    {
        System.out.println( "isRedirectUrlSafe" );

        MockHttpServletRequest request = new MockHttpServletRequest( );

        // Assert False
        String strUrl = "http://anothersite.com";
        request.setParameter( "url", strUrl );
        assertFalse( SecurityUtil.isInternalRedirectUrlSafe( strUrl, request ) );

        strUrl = "//anothersite.com";
        request.setParameter( "url", strUrl );
        assertFalse( SecurityUtil.isInternalRedirectUrlSafe( strUrl, request ) );

        strUrl = "file://my.txt";
        request.setParameter( "url", strUrl );
        assertFalse( SecurityUtil.isInternalRedirectUrlSafe( strUrl, request ) );

        strUrl = "javascript:alert('hello');";
        request.setParameter( "url", strUrl );
        assertFalse( SecurityUtil.isInternalRedirectUrlSafe( strUrl, request ) );

        strUrl = "opera-http://anothersite.com";
        request.setParameter( "url", strUrl );
        assertFalse( SecurityUtil.isInternalRedirectUrlSafe( strUrl, request ) );
        
        strUrl = "/\\\\redirect.ywh.at";
        request.setParameter( "url", strUrl );
        assertFalse( SecurityUtil.isInternalRedirectUrlSafe( strUrl, request ) );

        // percent-encoded "\/\/redirect.ywh.at/..." : the browser resolves it as the protocol-relative URL "//redirect.ywh.at/..."
        strUrl = "%5C%2F%5C%2Fredirect.ywh.at%2Fjspaa%2Fsite%2FPortal.jsp";
        request.setParameter( "url", strUrl );
        assertFalse( SecurityUtil.isInternalRedirectUrlSafe( strUrl, request ) );

        // double percent-encoded variant of the same payload
        strUrl = "%255C%252F%255C%252Fredirect.ywh.at";
        request.setParameter( "url", strUrl );
        assertFalse( SecurityUtil.isInternalRedirectUrlSafe( strUrl, request ) );

        // percent-encoded "//anothersite.com"
        strUrl = "%2F%2Fanothersite.com";
        request.setParameter( "url", strUrl );
        assertFalse( SecurityUtil.isInternalRedirectUrlSafe( strUrl, request ) );

        // percent-encoded "https://anothersite.com" with mixed case scheme
        strUrl = "HtTpS%3A%2F%2Fanothersite.com";
        request.setParameter( "url", strUrl );
        assertFalse( SecurityUtil.isInternalRedirectUrlSafe( strUrl, request ) );

        strUrl = "http://another.subdomain.mylutece.com";
        request.setParameter( "url", strUrl );
        String strUrlPatterns = "http://**.lutece.com,https://**.lutece.com";
        assertFalse( SecurityUtil.isInternalRedirectUrlSafe( strUrl, request, strUrlPatterns ) );
        
        
        // Assert True
        strUrl = null;
        assertTrue( SecurityUtil.isInternalRedirectUrlSafe( strUrl, request ) );

        strUrl = "";
        assertTrue( SecurityUtil.isInternalRedirectUrlSafe( strUrl, request ) );

        strUrl = "/jsp/site/Portal.jsp";
        request.setParameter( "url", strUrl );
        assertTrue( SecurityUtil.isInternalRedirectUrlSafe( strUrl, request ) );

        strUrl = "Another.jsp";
        request.setParameter( "url", strUrl );
        assertTrue( SecurityUtil.isInternalRedirectUrlSafe( strUrl, request ) );

        strUrl = "http://localhost/myapp/jsp/site/Portal.jsp";
        request.setParameter( "url", strUrl );
        assertTrue( SecurityUtil.isInternalRedirectUrlSafe( strUrl, request ) );

        strUrl = "http://another.subdomain.lutece.com";
        request.setParameter( "url", strUrl );
        strUrlPatterns = "http://**.lutece.com/**,https://**.lutece.com/**";
        assertTrue( SecurityUtil.isInternalRedirectUrlSafe( strUrl, request, strUrlPatterns ) );

    }

    /**
     * Request of a site served at http://p30.example/lutece/
     *
     * @return the request
     */
    private static MockHttpServletRequest getSiteRequest( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setServerName( "p30.example" );
        request.setContextPath( "/lutece" );

        return request;
    }

    /**
     * Request of a site whose base URL writes the default port explicitly (https://p30.example:443/lutece/, e.g. lutece.base.url behind a proxy)
     *
     * @return the request
     */
    private static MockHttpServletRequest getSiteRequestWithExplicitDefaultPort( )
    {
        MockHttpServletRequest request = getSiteRequest( );
        request.getSession( true ).setAttribute( AppPathService.SESSION_BASE_URL, "https://p30.example:443/lutece/" );

        return request;
    }

    /**
     * LUT-36139: values a browser reads as an external URL must never be accepted as internal redirect URLs (upper-case schemes, backslashes, control
     * characters, leading white space, user information, other host or port).
     */
    @Test
    public void testIsInternalRedirectUrlSafeRefusesExternalUrls( )
    {
        MockHttpServletRequest request = getSiteRequest( );
        String [ ] unsafeUrls = {
                "HTTPS:evil.example", "Https:/evil.example", "HTTPS://evil.example", "hTtP://evil.example", "http:evil.example", "https:evil.example",
                "JAVASCRIPT:alert(1)", "JavaScript:alert(1)", "javascript:alert(1)", "data:text/html,<script>alert(1)</script>", "VBScript:x",
                "mailto:someone@evil.example", "evil:payload", "file://my.txt", "ftp://p30.example/lutece/",
                "\\/evil.example", "\\\\evil.example", "/\\evil.example", "/\\\\evil.example", "\\evil.example",
                "/\t/evil.example", "\t//evil.example", "/\n/evil.example", "/\r/evil.example", "java\tscript:alert(1)", "/\u0000/evil.example",
                "/\u007f/evil.example", "/\u0085/evil.example", "jsp/site/Portal.jsp?page=x\r\nSet-Cookie:a=b",
                " //evil.example", "  HTTPS:evil.example", " \\\\evil.example", " jsp/site/Portal.jsp?page=x", "\u00a0//evil.example", "\u3000jsp/site/Portal.jsp",
                "//evil.example", "///evil.example", "//evil.example/lutece/", "//p30.example/lutece/",
                "http://evil.example", "https://evil.example/lutece/jsp/site/Portal.jsp", "http://p30.example.evil.example/lutece/",
                "http://p30.example@evil.example/lutece/", "http://evil.example@p30.example/lutece/", "http://p30.example:8080/lutece/",
                "https://p30.example/lutece/", "http://p30.example:443/lutece/", "http://p30.example/other/jsp/site/Portal.jsp",
                "http://p30.example/lutece/../other/", "http://p30.example/lutece/\\@evil.example", "http://p30.example/lutece/x y",
                "http:///lutece/", "http://[::1/lutece/"
        };

        for ( String strUrl : unsafeUrls )
        {
            assertFalse( "should be refused: " + strUrl, SecurityUtil.isInternalRedirectUrlSafe( strUrl, request ) );
            assertFalse( "should be refused: " + strUrl, SecurityUtil.isInternalRedirectUrlSafe( strUrl, request, "http://**.lutece.com/**" ) );
        }
    }

    /**
     * LUT-36139: internal URLs used by Lutece and its plugins stay accepted.
     */
    @Test
    public void testIsInternalRedirectUrlSafeAcceptsInternalUrls( )
    {
        MockHttpServletRequest request = getSiteRequest( );
        String [ ] safeUrls = {
                "jsp/site/Portal.jsp?page=x", "jsp/site/Portal.jsp?page=appointment&view=getMyAppointments", "/lutece/jsp/site/Portal.jsp?page=x",
                "/lutece/jsp/admin/AdminMenu.jsp", "jsp/admin/AdminMenu.jsp", "Portal.jsp", "Portal.jsp?page=x", "Another.jsp", "../jsp/site/Portal.jsp",
                "../x", "./Portal.jsp", "?page=x", "#anchor", "?heure=12:30", "jsp/site/Portal.jsp?page=x&time=12:30", "jsp/site/Portal.jsp?page=x#a:b",
                "jsp/admin/plugins/workflow/Comment.jsp?return_url=jsp%2Fadmin", "/lutece/servlet/plugins/oauth2/callback", "jsp/site/Portal.jsp?page=x ",
                "jsp/site/Portal.jsp?page=a%20b", "jsp/site/Portal.jsp?page=search&query=a%0Ab%5Cc%2F%2Fd",
                "jsp/site/Portal.jsp?page=x&back=http%3A%2F%2Fwww.lutece.com", "Portal.jsp?page=%C3%A9t%C3%A9",
                // absolute URLs of the application
                "http://p30.example/lutece/", "http://p30.example/lutece", "http://p30.example/lutece/jsp/site/Portal.jsp?page=x",
                "HTTP://P30.EXAMPLE/lutece/jsp/site/Portal.jsp", "http://p30.example:80/lutece/jsp/admin/AdminMenu.jsp",
                "http://p30.example/lutece/jsp/site/Portal.jsp?page=x#a", "http://p30.example/lutece/./jsp/../jsp/site/Portal.jsp"
        };

        for ( String strUrl : safeUrls )
        {
            assertTrue( "should be accepted: " + strUrl, SecurityUtil.isInternalRedirectUrlSafe( strUrl, request ) );
        }
    }

    /**
     * LUT-36139: the AntPathMatcher patterns are applied to the parsed scheme, host, port and path: the fragment, the query string or the user information
     * cannot fake the host (https://evil.example#.lutece.com/ was accepted by https://**.lutece.com/**).
     */
    @Test
    public void testIsInternalRedirectUrlSafePatternsApplyToTheParsedHost( )
    {
        MockHttpServletRequest request = getSiteRequest( );
        String strPatterns = "https://**.lutece.com/**";

        assertTrue( SecurityUtil.isInternalRedirectUrlSafe( "https://www.lutece.com/site/", request, strPatterns ) );
        assertTrue( SecurityUtil.isInternalRedirectUrlSafe( "https://WWW.Lutece.com/site/page?x=1#y", request, strPatterns ) );
        assertTrue( SecurityUtil.isInternalRedirectUrlSafe( "https://www.lutece.com:443/site/", request, strPatterns ) );

        String [ ] unsafeUrls = {
                "https://evil.example#.lutece.com/", "https://evil.example?.lutece.com/", "https://evil.example/#.lutece.com/",
                "https://evil.example/?x=.lutece.com/", "https://www.lutece.com@evil.example/", "https://evil.example\\@www.lutece.com/",
                "https://evil.example\\.lutece.com/", "HTTPS:www.lutece.com", "https://www.lutece.com.evil.example/", "http://www.lutece.com/",
                "https://www.lutece.com:8443/site/", "//www.lutece.com/site/"
        };

        for ( String strUrl : unsafeUrls )
        {
            assertFalse( "should be refused: " + strUrl, SecurityUtil.isInternalRedirectUrlSafe( strUrl, request, strPatterns ) );
        }
    }

    /**
     * LUT-36139: defense in depth for the callers that decode the URL after the check. A relative URL whose path, percent-decoded until it is stable (at
     * most 3 passes), is not a relative URL on the same host is refused (LUT-32692: %5C%2F%5C%2Fredirect.ywh.at), as an invalid percent sequence. A URL
     * nested in the query string is not decoded and stays accepted.
     */
    @Test
    public void testIsInternalRedirectUrlSafeDecodedPath( )
    {
        MockHttpServletRequest request = getSiteRequest( );
        String [ ] unsafeUrls = {
                // LUT-32692
                "%5C%2F%5C%2Fredirect.ywh.at%2Fjspaa%2Fsite%2FPortal.jsp", "%255C%252F%255C%252Fredirect.ywh.at", "%2F%2Fanothersite.com",
                "HtTpS%3A%2F%2Fanothersite.com",
                // decoded path
                "%2F%2Fevil.example", "%2f%2fevil.example", "/%2F/evil.example", "/%2fevil.example", "%5C%5Cevil.example", "/%5Cevil.example",
                "/%09/evil.example", "/%0A/evil.example", "jsp/%0D%0ASet-Cookie:a=b/x.jsp", "%20//evil.example", "HTTPS%3Aevil.example",
                "https%3A//evil.example", "javascript%3Aalert(1)", "%6Aavascript%3Aalert(1)",
                // multiple encoding: refused at each pass, still encoded after 3 passes
                "%252F%252Fevil.example", "%25252F%25252Fevil.example", "%2525252F%2525252Fevil.example", "%25252525252Fx.jsp",
                // invalid percent sequences: refused, never an error
                "%zz", "jsp/site/%zz/Portal.jsp", "Portal.jsp%", "Portal.jsp%2", "/lutece/%G0/x.jsp", "%2525"
        };

        for ( String strUrl : unsafeUrls )
        {
            assertFalse( "should be refused: " + strUrl, SecurityUtil.isInternalRedirectUrlSafe( strUrl, request ) );
        }

        String [ ] safeUrls = {
                "/jsp/site/Portal.jsp?back=https%3A%2F%2Fsite", "/lutece/jsp/site/Portal.jsp?page=x&back=https%3A%2F%2Fsite%2Fjsp%2Fsite%2FPortal.jsp",
                "jsp/site/Portal.jsp?page=x#%2F%2Fevil", "jsp/site/Portal.jsp?q=%zz", "jsp/site/Portal.jsp?q=100%", "jsp/site/a+b/Portal.jsp",
                "+jsp/Portal.jsp", "jsp/site/caf%C3%A9.jsp", "jsp/site/a%20b.jsp", "jsp/site/a%2Fb.jsp", "%2541.jsp"
        };

        for ( String strUrl : safeUrls )
        {
            assertTrue( "should be accepted: " + strUrl, SecurityUtil.isInternalRedirectUrlSafe( strUrl, request ) );
        }
    }

    /**
     * LUT-36139: the decoded value is only used for the check: the warning logs the original value (protected against log forging), never the decoded one
     * (URLDecoder turns '+' into a space).
     */
    @Test
    public void testIsInternalRedirectUrlSafeLogsTheOriginalValue( )
    {
        MockHttpServletRequest request = getSiteRequest( );
        String strUrl = "%2F%2F+evil.example";
        List<String> listMessages = new CopyOnWriteArrayList<>( );
        org.apache.logging.log4j.core.Logger logger = (org.apache.logging.log4j.core.Logger) LogManager.getLogger( "lutece.security.http" );
        Appender appender = new AbstractAppender( "LUT-36139", null, null, true, Property.EMPTY_ARRAY )
        {
            @Override
            public void append( LogEvent event )
            {
                listMessages.add( event.getMessage( ).getFormattedMessage( ) );
            }
        };
        Level previousLevel = logger.getLevel( );
        appender.start( );
        logger.addAppender( appender );
        logger.setLevel( Level.WARN );

        try
        {
            assertFalse( SecurityUtil.isInternalRedirectUrlSafe( strUrl, request ) );
        }
        finally
        {
            logger.removeAppender( appender );
            logger.setLevel( previousLevel );
            appender.stop( );
        }

        assertTrue( "the original value is logged", listMessages.stream( ).anyMatch( strMessage -> strMessage.contains( strUrl ) ) );
        assertFalse( "the decoded value is never logged",
                listMessages.stream( ).anyMatch( strMessage -> strMessage.contains( "// evil" ) || strMessage.contains( "//+evil" ) ) );
    }

    /**
     * LUT-36146: a URL refused because of its control characters is logged without them: a lone carriage return or an escape sequence can neither forge
     * nor rewrite a log line (logForgingProtect of 7.x only marks the line feeds).
     */
    @Test
    public void testIsInternalRedirectUrlSafeLogsNoControlCharacter( )
    {
        MockHttpServletRequest request = getSiteRequest( );
        String strUrl = "/x\rFORGED\u001b[31mx\u0008y\r\nz";
        List<String> listMessages = new CopyOnWriteArrayList<>( );
        org.apache.logging.log4j.core.Logger logger = (org.apache.logging.log4j.core.Logger) LogManager.getLogger( "lutece.security.http" );
        Appender appender = new AbstractAppender( "LUT-36146", null, null, true, Property.EMPTY_ARRAY )
        {
            @Override
            public void append( LogEvent event )
            {
                listMessages.add( event.getMessage( ).getFormattedMessage( ) );
            }
        };
        Level previousLevel = logger.getLevel( );
        appender.start( );
        logger.addAppender( appender );
        logger.setLevel( Level.WARN );

        try
        {
            assertFalse( SecurityUtil.isInternalRedirectUrlSafe( strUrl, request ) );
        }
        finally
        {
            logger.removeAppender( appender );
            logger.setLevel( previousLevel );
            appender.stop( );
        }

        assertEquals( 1, listMessages.size( ) );

        // the user data block written by logForgingProtect (the request dump that follows ends its own lines with CRLF)
        String strMessage = listMessages.get( 0 );
        int nBegin = strMessage.indexOf( "** USER INPUT DATA : BEGIN" );
        int nEnd = strMessage.indexOf( "** USER INPUT DATA : END" );
        assertTrue( "the value is logged in a user data block", nBegin >= 0 && nEnd > nBegin );
        String strUserData = strMessage.substring( nBegin, nEnd );
        assertTrue( "control characters neutralized: " + strUserData, strUserData.contains( "/x\n** FORGED?[31mx?y\n** z" ) );
        assertFalse( "a lone CR must not pass through", strUserData.contains( "\r" ) );
        assertFalse( "an ANSI escape must not pass through", strUserData.contains( "\u001b" ) );
        assertFalse( "a backspace must not pass through", strUserData.contains( "\u0008" ) );
    }

    /**
     * LUT-36139: return URL check of module-workflow-upload (UploadJspBean.getSafeReturnUrl): the URL of the browser, written without port, is checked
     * first, then the same URL with the default port of its scheme written explicitly. Both are accepted when the base URL writes the default port.
     */
    @Test
    public void testIsInternalRedirectUrlSafeWithTheDefaultPort( )
    {
        MockHttpServletRequest request = getSiteRequestWithExplicitDefaultPort( );

        assertTrue( SecurityUtil.isInternalRedirectUrlSafe( "https://p30.example/lutece/jsp/admin/AdminMenu.jsp", request ) );
        assertTrue( SecurityUtil.isInternalRedirectUrlSafe( "https://p30.example:443/lutece/jsp/admin/AdminMenu.jsp", request ) );
        assertTrue( SecurityUtil.isInternalRedirectUrlSafe( "https://P30.example:443/lutece/jsp/admin/plugins/workflow/x.jsp?id=1&return_url=a", request ) );
        assertTrue( SecurityUtil.isInternalRedirectUrlSafe( "jsp/admin/AdminMenu.jsp", request ) );

        assertFalse( SecurityUtil.isInternalRedirectUrlSafe( "https://p30.example:8443/lutece/jsp/admin/AdminMenu.jsp", request ) );
        assertFalse( SecurityUtil.isInternalRedirectUrlSafe( "http://p30.example/lutece/jsp/admin/AdminMenu.jsp", request ) );
        assertFalse( SecurityUtil.isInternalRedirectUrlSafe( "http://p30.example:443/lutece/jsp/admin/AdminMenu.jsp", request ) );
        assertFalse( SecurityUtil.isInternalRedirectUrlSafe( "https://evil.example:443/lutece/jsp/admin/AdminMenu.jsp", request ) );
        assertFalse( SecurityUtil.isInternalRedirectUrlSafe( "https://p30.example@evil.example:443/lutece/", request ) );
        assertFalse( SecurityUtil.isInternalRedirectUrlSafe( "https://evil.example@p30.example:443/lutece/", request ) );
        assertFalse( SecurityUtil.isInternalRedirectUrlSafe( "HTTPS:p30.example:443/lutece/", request ) );
    }
}
