/*
 * Copyright (c) 2002-2022, City of Paris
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
package fr.paris.lutece.portal.service.util;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.resource.loader.ResourceNotFoundException;
import fr.paris.lutece.portal.web.LocalVariables;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.util.ReferenceList;
import jakarta.servlet.http.HttpServletRequest;

/**
 * AppPathService Test Class
 */
public class AppPathServiceTest extends LuteceTestCase
{
    // TODO D�comenter les virtuals host dans config.properties...
    private static final String PROPERTY_VIRTUAL_HOST_KEY_PARAMETER = "virtualHostKey.parameterName";
    private static final String PROPERTY_BASE_URL = "lutece.base.url";
    private static final String FRAGMENT_END_PATH_CONF = "/WEB-INF/conf/";
    // Declared in webapp/WEB-INF/conf/config.properties, with no value
    private static final String PROPERTY_DECLARED_WITHOUT_VALUE = "lutece.prod.url";
    private static final String PROPERTY_MISSING = "lutece.path.that.is.not.declared";

   
    /**
     * Test of getWebAppPath method, of class fr.paris.lutece.portal.service.util.AppPathService. FIXME : uncomment this method when a better way to find real
     * app path is found.
     */

    /*
     * public void testGetWebAppPath( ) { System.out.println( "getWebAppPath" );
     * 
     * String expResult = WEBAPP_PATH; String result = AppPathService.getWebAppPath( ); assertNotNull( result ); }
     */

    /**
     * Test of getResourceAsStream method, of class fr.paris.lutece.portal.service.util.AppPathService.
     */
    @Test
    public void testGetResourceAsStream( ) throws IOException, ResourceNotFoundException
    {
        System.out.println( "getResourceAsStream" );

        String strPath = FRAGMENT_END_PATH_CONF;
        String strFilename = "lutece.properties";

        InputStream is = AppPathService.getResourceStream( strPath, strFilename );
        assertNotNull( is );

        // Don't forget to close the file input stream
        if ( is != null )
        {
            is.close( );
        }
    }

    /**
     * A key declared with an empty value resolves to null just like an absent key, so getPath used to report both as not found. The exception must now name the
     * actual cause, an empty declaration being fixed in a different place than a missing one.
     */
    @Test
    public void testGetPathWhenPropertyIsDeclaredWithoutValue( )
    {
        assertNull( AppPropertiesService.getProperty( PROPERTY_DECLARED_WITHOUT_VALUE ) );
        assertTrue( AppPropertiesService.isPropertyDeclared( PROPERTY_DECLARED_WITHOUT_VALUE ),
                "The key must be known to the configuration even without a value" );

        AppException e = assertThrows( AppException.class, ( ) -> AppPathService.getPath( PROPERTY_DECLARED_WITHOUT_VALUE ) );
        assertTrue( e.getMessage( ).contains( "declared with an empty value" ), e.getMessage( ) );
    }

    /**
     * Test of getPath method with a key that no configuration source declares.
     */
    @Test
    public void testGetPathWhenPropertyIsMissing( )
    {
        assertFalse( AppPropertiesService.isPropertyDeclared( PROPERTY_MISSING ) );

        AppException e = assertThrows( AppException.class, ( ) -> AppPathService.getPath( PROPERTY_MISSING ) );
        assertTrue( e.getMessage( ).contains( "not found in the properties file" ), e.getMessage( ) );
    }

    /**
     * Test of getAbsolutePathFromRelativePath method, of class fr.paris.lutece.portal.service.util.AppPathService. FIXME : uncomment this method when a better
     * way to find real app path is found.
     */

    /*
     * public void testGetAbsolutePathFromRelativePath( ) { System.out.println( "getAbsolutePathFromRelativePath" );
     * 
     * String strDirectory = FRAGMENT_END_PATH_TEMPLATES;
     * 
     * String expResult = strDirectory; String result = AppPathService.getAbsolutePathFromRelativePath( strDirectory ); assertNotNull( result ); assertTrue(
     * result.endsWith( expResult ) ); }
     */

    /**
     * Test of getBaseUrl method, of class fr.paris.lutece.portal.service.util.AppPathService.
     */
    @Test
    public void testGetBaseUrl( )
    {
        System.out.println( "getBaseUrl" );

        HttpServletRequest request = null;

        // Test case where base url is defined in the properties. Can't test dynamic base Url.
        String expResult = AppPropertiesService.getProperty( PROPERTY_BASE_URL );

        if ( expResult != null )
        {
            expResult += "/";

            String result = AppPathService.getBaseUrl( request );
            assertEquals( expResult, result );
        }
    }

    /**
     * Test of getAvailableVirtualHosts method, of class fr.paris.lutece.portal.service.util.AppPathService.
     */
    @Test
    public void testGetAvailableVirtualHosts( )
    {
        System.out.println( "getAvailableVirtualHosts" );

        ReferenceList result = AppPathService.getAvailableVirtualHosts( );

        if ( result != null )
        {
            assertTrue( result.size( ) == 2 );
        }
    }

    /**
     * Test of getVirtualHostKey method, of class fr.paris.lutece.portal.service.util.AppPathService.
     */
    @Test
    public void testGetVirtualHostKey( )
    {
        System.out.println( "getVirtualHostKey" );

        MockHttpServletRequest request = new MockHttpServletRequest( );
        String strParameter = AppPropertiesService.getProperty( PROPERTY_VIRTUAL_HOST_KEY_PARAMETER );
        ReferenceList listKeys = AppPathService.getAvailableVirtualHosts( );

        if ( listKeys != null )
        {
            String strKey = listKeys.get( 0 ).getCode( );
            request.addParameter( strParameter, strKey );

            String expResult = strKey;
            String result = AppPathService.getVirtualHostKey( request );
            assertEquals( expResult, result );
        }
    }

    /**
     * The url of a mail link comes from the configuration: the host of the request is used only when lutece.security.allowedHosts lists it,
     * and the base url kept in session (computed from a request) is ignored
     */
    @Test
    public void testGetTrustedBaseUrl( )
    {
        assertNull( AppPropertiesService.getProperty( PROPERTY_BASE_URL ), "test written for a site without lutece.base.url" );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addHeader( "Host", "forged.example.test" );
        request.getSession( true ).setAttribute( AppPathService.SESSION_BASE_URL, "http://forged.example.test/" );

        assertNull( AppPathService.getTrustedBaseUrl( request ), "host not listed" );

        System.setProperty( "lutece.security.allowedHosts", "www.example.test, FORGED.example.test" );
        try
        {
            String strUrl = AppPathService.getTrustedBaseUrl( request );
            assertNotNull( (Object) strUrl, "listed host" );
            assertTrue( strUrl.startsWith( "http://forged.example.test" ) && strUrl.endsWith( "/" ), strUrl );
        }
        finally
        {
            System.clearProperty( "lutece.security.allowedHosts" );
        }

        System.setProperty( PROPERTY_BASE_URL, "https://www.example.test/site" );
        try
        {
            assertEquals( "https://www.example.test/site/", AppPathService.getTrustedBaseUrl( request ) );
        }
        finally
        {
            System.clearProperty( PROPERTY_BASE_URL );
        }
    }

    /**
     * The port of a mail link comes from the Host header too: a port other than the default one or the port the request was received on
     * must be listed with the host
     */
    @Test
    public void testGetTrustedBaseUrlPort( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( ) {
            @Override
            public int getServerPort( )
            {
                return 8444;
            }

            @Override
            public int getLocalPort( )
            {
                return 8080;
            }
        };
        request.addHeader( "Host", "www.example.test:8444" );

        System.setProperty( "lutece.security.allowedHosts", "www.example.test" );
        try
        {
            assertNull( AppPathService.getTrustedBaseUrl( request ), "host listed, port of the Host header not listed" );
            System.setProperty( "lutece.security.allowedHosts", "www.example.test:8444" );
            String strUrl = AppPathService.getTrustedBaseUrl( request );
            assertNotNull( (Object) strUrl, "host and port listed" );
            assertTrue( strUrl.contains( ":8444" ), strUrl );
        }
        finally
        {
            System.clearProperty( "lutece.security.allowedHosts" );
        }
    }

    /**
     * Without lutece.base.url, a request whose host is not listed gets the configured prod url: lutece.prod.url for the front office,
     * lutece.admin.prod.url then lutece.prod.url for the back office. A listed host comes first, for both offices.
     */
    @Test
    public void testGetTrustedBaseUrlFallsBackToTheProdUrls( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addHeader( "Host", "forged.example.test" );

        System.setProperty( "lutece.prod.url", "https://front.example.test/site" );
        try
        {
            assertEquals( "https://front.example.test/site/", AppPathService.getTrustedBaseUrl( request ), "front office: prod url" );
            assertEquals( "https://front.example.test/site/", AppPathService.getTrustedAdminBaseUrl( request ),
                    "back office without its own prod url: prod url" );
            assertEquals( "https://front.example.test/site/", AppPathService.getTrustedBaseUrl( null ), "no request: prod url" );

            System.setProperty( "lutece.admin.prod.url", "https://admin.example.test/site/" );
            assertEquals( "https://admin.example.test/site/", AppPathService.getTrustedAdminBaseUrl( request ), "back office: admin prod url" );
            assertEquals( "https://front.example.test/site/", AppPathService.getTrustedBaseUrl( request ), "front office: never the admin url" );

            System.setProperty( "lutece.security.allowedHosts", "admin.example.test" );
            MockHttpServletRequest requestAdmin = new MockHttpServletRequest( );
            requestAdmin.addHeader( "Host", "admin.example.test" );
            assertEquals( "https://admin.example.test/site/", AppPathService.getTrustedBaseUrl( requestAdmin ),
                    "the allowed host of the request comes before the front prod url, with the configured url of that host" );
            assertEquals( "https://front.example.test/site/", AppPathService.getTrustedBaseUrl( request ), "host not listed: prod url" );
        }
        finally
        {
            System.clearProperty( "lutece.prod.url" );
            System.clearProperty( "lutece.admin.prod.url" );
            System.clearProperty( "lutece.security.allowedHosts" );
        }

        assertNull( AppPathService.getTrustedBaseUrl( request ), "nothing configured: no url" );
        assertNull( AppPathService.getTrustedAdminBaseUrl( request ), "nothing configured: no url" );
    }

    /**
     * A request seen in http (proxy whose forwarded headers are not read) through an allowed host: the configured url of that host gives the
     * scheme https and the context path, never the http url of the request
     */
    @Test
    public void testGetTrustedBaseUrlTakesTheConfiguredUrlOfTheAllowedHost( )
    {
        MockHttpServletRequest requestFront = new MockHttpServletRequest( );
        requestFront.addHeader( "Host", "front.example.test" );
        MockHttpServletRequest requestAdmin = new MockHttpServletRequest( );
        requestAdmin.addHeader( "Host", "ADMIN.example.test" );
        MockHttpServletRequest requestOther = new MockHttpServletRequest( );
        requestOther.addHeader( "Host", "other.example.test" );

        System.setProperty( "lutece.prod.url", "https://front.example.test/site/" );
        System.setProperty( "lutece.admin.prod.url", "https://admin.example.test/bo" );
        System.setProperty( "lutece.security.allowedHosts", "front.example.test, admin.example.test, other.example.test" );
        try
        {
            assertEquals( "https://front.example.test/site/", AppPathService.getTrustedBaseUrl( requestFront ) );
            assertEquals( "https://admin.example.test/bo/", AppPathService.getTrustedAdminBaseUrl( requestAdmin ), "host compared without case" );
            assertEquals( "https://admin.example.test/bo/", AppPathService.getTrustedBaseUrl( requestAdmin ), "the url of the host of the request" );
            String strUrl = AppPathService.getTrustedBaseUrl( requestOther );
            assertTrue( strUrl.startsWith( "http://other.example.test" ), "an allowed host without configured url: the url of the request " + strUrl );
        }
        finally
        {
            System.clearProperty( "lutece.prod.url" );
            System.clearProperty( "lutece.admin.prod.url" );
            System.clearProperty( "lutece.security.allowedHosts" );
        }
    }

    /**
     * A site with two hosts: the link to the back office has the url of the back office, and the link to the front office has the url of the front office,
     * for a request of each side and without request
     */
    @Test
    public void testGetAdminProdUrlWithTwoHosts( )
    {
        MockHttpServletRequest requestFront = newRequest( "front.example.test", "/jsp/site/Portal.jsp" );
        MockHttpServletRequest requestAdmin = newRequest( "admin.example.test", "/jsp/admin/AdminMenu.jsp" );

        try
        {
            System.setProperty( "lutece.prod.url", "https://front.example.test/site" );
            System.setProperty( "lutece.admin.prod.url", " https://admin.example.test/site " );

            for ( HttpServletRequest request : new HttpServletRequest [ ] { requestFront, requestAdmin, null } )
            {
                assertEquals( "https://admin.example.test/site/", AppPathService.getAdminProdUrl( request ) );
                assertEquals( "https://front.example.test/site/", AppPathService.getProdUrl( request ) );
            }
            assertEquals( "https://admin.example.test/site/", AppPathService.getAdminProdUrl( "https://other.example.test/" ) );
        }
        finally
        {
            clearUrls( );
        }
    }

    /**
     * Without lutece.admin.prod.url: the url of a request of the back office, otherwise lutece.prod.url
     */
    @Test
    public void testGetAdminProdUrlWithTheProdUrlOnly( )
    {
        try
        {
            System.setProperty( "lutece.prod.url", "https://front.example.test/site" );

            String strUrl = AppPathService.getAdminProdUrl( newRequest( "admin.example.test", "/jsp/admin/AdminMenu.jsp" ) );
            assertTrue( strUrl.startsWith( "http://admin.example.test" ) && strUrl.endsWith( "/" ), strUrl );
            assertEquals( "https://front.example.test/site/", AppPathService.getAdminProdUrl( newRequest( "front.example.test", "/jsp/site/Portal.jsp" ) ) );
            assertEquals( "https://front.example.test/site/", AppPathService.getAdminProdUrl( (HttpServletRequest) null ) );
            assertEquals( "https://admin.example.test/site/", AppPathService.getAdminProdUrl( "https://admin.example.test/site" ) );
            assertEquals( "https://front.example.test/site/", AppPathService.getAdminProdUrl( (String) null ) );
        }
        finally
        {
            clearUrls( );
        }
    }

    /**
     * Without any property, the url of the request as before, and an empty url without request
     */
    @Test
    public void testGetAdminProdUrlWithoutProperty( )
    {
        clearUrls( );
        MockHttpServletRequest requestFront = newRequest( "www.example.test", "/jsp/site/Portal.jsp" );
        MockHttpServletRequest requestAdmin = newRequest( "www.example.test", "/jsp/admin/AdminMenu.jsp" );

        assertEquals( AppPathService.getBaseUrl( requestFront ), AppPathService.getAdminProdUrl( requestFront ) );
        assertEquals( AppPathService.getBaseUrl( requestAdmin ), AppPathService.getAdminProdUrl( requestAdmin ) );
        assertEquals( "", AppPathService.getAdminProdUrl( (HttpServletRequest) null ) );
        assertEquals( "", AppPathService.getAdminProdUrl( (String) null ) );
    }

    /**
     * lutece.base.url gives the url of the back office when lutece.admin.prod.url is not set, and the prod urls of another host are found at startup
     */
    @Test
    public void testGetAdminProdUrlWithTheBaseUrl( )
    {
        try
        {
            System.setProperty( "lutece.base.url", "https://www.example.test/site" );
            System.setProperty( "lutece.prod.url", "https://WWW.example.test/site/" );
            assertEquals( "https://www.example.test/site/", AppPathService.getAdminProdUrl( newRequest( "other.example.test", "/jsp/admin/AdminMenu.jsp" ) ) );
            assertTrue( AppPathService.getProdUrlsOfAnotherHost( ).isEmpty( ), "same host" );

            System.setProperty( "lutece.admin.prod.url", "https://admin.example.test/site" );
            assertEquals( "https://admin.example.test/site/", AppPathService.getAdminProdUrl( (HttpServletRequest) null ) );
            assertEquals( List.of( "lutece.admin.prod.url" ), AppPathService.getProdUrlsOfAnotherHost( ) );

            System.clearProperty( "lutece.base.url" );
            assertTrue( AppPathService.getProdUrlsOfAnotherHost( ).isEmpty( ), "no base url" );
        }
        finally
        {
            clearUrls( );
        }
    }

    /**
     * With a list of hosts and no url in the configuration: a listed host gives the url, another one gives an empty url, without any slash
     */
    @Test
    public void testProdUrlsWithAllowedHosts( )
    {
        clearUrls( );
        System.setProperty( "lutece.security.allowedHosts", "www.example.test, admin.example.test:8443" );
        try
        {
            for ( String strPath : new String [ ] { "/jsp/site/Portal.jsp", "/jsp/admin/AdminMenu.jsp" } )
            {
                MockHttpServletRequest request = newRequest( "WWW.example.test", strPath );
                assertEquals( AppPathService.getBaseUrl( request ), AppPathService.getProdUrl( request ), "listed host" );
                assertEquals( AppPathService.getBaseUrl( request ), AppPathService.getAdminProdUrl( request ), "listed host" );

                for ( String strHost : new String [ ] { "other.example.test", "admin.example.test" } )
                {
                    MockHttpServletRequest requestOther = newRequest( strHost, strPath );
                    assertEquals( "", AppPathService.getProdUrl( requestOther ), strHost );
                    assertEquals( "", AppPathService.getAdminProdUrl( requestOther ), strHost );
                }
            }
        }
        finally
        {
            clearUrls( );
        }
    }

    /**
     * The url stored in session is used only when it is the one of a configured virtual host
     */
    @Test
    public void testProdUrlsWithTheUrlOfTheSession( )
    {
        clearUrls( );
        System.setProperty( "lutece.security.allowedHosts", "www.example.test" );
        System.setProperty( "virtualHostKeys", "one, two" );
        System.setProperty( "virtualHost.two.baseUrl", "https://two.example.test/site" );
        try
        {
            for ( String strPath : new String [ ] { "/jsp/site/Portal.jsp", "/jsp/admin/AdminMenu.jsp" } )
            {
                MockHttpServletRequest request = newRequest( "www.example.test", strPath );
                String strRequestUrl = AppPathService.getBaseUrl( request );
                request.getSession( true ).setAttribute( AppPathService.SESSION_BASE_URL, "http://other.example.test/" );
                assertEquals( strRequestUrl, AppPathService.getProdUrl( request ), "another url in session" );
                assertEquals( strRequestUrl, AppPathService.getAdminProdUrl( request ), "another url in session" );

                MockHttpServletRequest requestTwo = newRequest( "www.example.test", strPath );
                requestTwo.getSession( true ).setAttribute( AppPathService.SESSION_BASE_URL, "https://two.example.test/site/" );
                assertEquals( "https://two.example.test/site/", AppPathService.getProdUrl( requestTwo ), "virtual host chosen at the login" );
                assertEquals( "https://two.example.test/site/", AppPathService.getAdminProdUrl( requestTwo ), "virtual host chosen at the login" );
            }
        }
        finally
        {
            clearUrls( );
        }
    }

    /**
     * The url of the virtual host given by the parameter of the request is a url of the configuration
     */
    @Test
    public void testProdUrlsWithTheVirtualHostOfTheRequest( )
    {
        clearUrls( );
        System.setProperty( "lutece.security.allowedHosts", "www.example.test" );
        System.setProperty( "virtualHostKey.parameterName", "vhost" );
        System.setProperty( "virtualHostKeys", "one, two" );
        System.setProperty( "virtualHost.two.baseUrl", "https://two.example.test/site " );
        try
        {
            for ( String strPath : new String [ ] { "/jsp/site/Portal.jsp", "/jsp/admin/AdminMenu.jsp" } )
            {
                MockHttpServletRequest request = newRequest( "other.example.test", strPath );
                request.addParameter( "vhost", "two" );
                assertEquals( "https://two.example.test/site/", AppPathService.getProdUrl( request ) );
                assertEquals( "https://two.example.test/site/", AppPathService.getAdminProdUrl( request ) );
            }
        }
        finally
        {
            clearUrls( );
        }
    }

    /**
     * The urls of the configuration are used whatever the host of the request, and the one of the listed host gives its scheme
     */
    @Test
    public void testProdUrlsWithAllowedHostsAndConfiguredUrls( )
    {
        clearUrls( );
        System.setProperty( "lutece.security.allowedHosts", "www.example.test, admin.example.test" );
        try
        {
            System.setProperty( "lutece.prod.url", "https://www.example.test/site" );
            MockHttpServletRequest requestOther = newRequest( "other.example.test", "/jsp/admin/AdminMenu.jsp" );
            assertEquals( "https://www.example.test/site/", AppPathService.getProdUrl( requestOther ) );
            assertEquals( "https://www.example.test/site/", AppPathService.getAdminProdUrl( requestOther ), "the next url of the configuration" );
            assertEquals( "https://www.example.test/site/", AppPathService.getAdminProdUrl( newRequest( "www.example.test", "/jsp/admin/AdminMenu.jsp" ) ),
                    "the request is seen in http" );

            System.clearProperty( "lutece.prod.url" );
            System.setProperty( "lutece.admin.prod.url", "https://admin.example.test/site" );
            assertEquals( "https://admin.example.test/site/", AppPathService.getAdminProdUrl( requestOther ) );
            assertEquals( "", AppPathService.getProdUrl( requestOther ) );
            assertEquals( "https://admin.example.test/site/", AppPathService.getProdUrl( newRequest( "admin.example.test", "/jsp/admin/AdminMenu.jsp" ) ),
                    "the url of the back office for a request of the back office" );

            System.clearProperty( "lutece.admin.prod.url" );
            System.setProperty( PROPERTY_BASE_URL, "https://base.example.test/site" );
            assertEquals( "https://base.example.test/site/", AppPathService.getProdUrl( requestOther ) );
            assertEquals( "https://base.example.test/site/", AppPathService.getAdminProdUrl( requestOther ) );
        }
        finally
        {
            clearUrls( );
        }
    }

    /**
     * Without a list of hosts, the url is the one of the request or of the session, as before
     */
    @Test
    public void testProdUrlsWithoutAllowedHosts( )
    {
        clearUrls( );
        MockHttpServletRequest request = newRequest( "other.example.test", "/jsp/admin/AdminMenu.jsp" );
        assertTrue( AppPathService.getProdUrl( request ).startsWith( "http://other.example.test" ) );
        assertTrue( AppPathService.getAdminProdUrl( request ).startsWith( "http://other.example.test" ) );

        MockHttpServletRequest requestSession = newRequest( "other.example.test", "/jsp/admin/AdminMenu.jsp" );
        requestSession.getSession( true ).setAttribute( AppPathService.SESSION_BASE_URL, "http://session.example.test/" );
        assertEquals( "http://session.example.test/", AppPathService.getProdUrl( requestSession ) );
        assertEquals( "http://session.example.test/", AppPathService.getAdminProdUrl( requestSession ) );
    }

    /**
     * Without request in parameter, the current one of the thread follows the same rule
     */
    @Test
    public void testProdUrlsOfTheCurrentRequest( )
    {
        clearUrls( );
        MockHttpServletRequest requestListed = newRequest( "www.example.test", "/jsp/admin/AdminMenu.jsp" );
        MockHttpServletRequest requestOther = newRequest( "other.example.test", "/jsp/admin/AdminMenu.jsp" );
        System.setProperty( "lutece.security.allowedHosts", "www.example.test" );
        try
        {
            assertEquals( "/", AppPathService.getProdUrl( (HttpServletRequest) null ), "no request at all: as before" );
            assertEquals( "", AppPathService.getAdminProdUrl( (HttpServletRequest) null ) );

            LocalVariables.setLocal( null, requestListed, null );
            assertEquals( AppPathService.getBaseUrl( requestListed ), AppPathService.getProdUrl( (HttpServletRequest) null ) );
            assertEquals( AppPathService.getBaseUrl( requestListed ), AppPathService.getAdminProdUrl( (HttpServletRequest) null ) );

            LocalVariables.setLocal( null, requestOther, null );
            assertEquals( "", AppPathService.getProdUrl( (HttpServletRequest) null ) );
            assertEquals( "", AppPathService.getAdminProdUrl( (HttpServletRequest) null ) );
        }
        finally
        {
            LocalVariables.setLocal( null, null, null );
            clearUrls( );
        }
    }

    /**
     * An error names the properties to set, not at each call, and never the host of the request
     */
    @Test
    public void testProdUrlsErrorWithoutTheHost( )
    {
        clearUrls( );
        MockHttpServletRequest request = newRequest( "other.example.test", "/jsp/admin/AdminMenu.jsp" );
        System.setProperty( "lutece.security.allowedHosts", "www.example.test" );
        try ( ErrorLogCapture capture = new ErrorLogCapture( ) )
        {
            for ( int i = 0; i < 100; i++ )
            {
                AppPathService.getProdUrl( request );
                AppPathService.getAdminProdUrl( request );
            }

            List<String> listFront = capture.getErrors( ).stream( ).filter( s -> s.startsWith( "The url of the front office is not known" ) ).toList( );
            List<String> listAdmin = capture.getErrors( ).stream( ).filter( s -> s.startsWith( "The url of the back office is not known" ) ).toList( );
            assertTrue( !listFront.isEmpty( ) && listFront.size( ) < 5, listFront.toString( ) );
            assertTrue( !listAdmin.isEmpty( ) && listAdmin.size( ) < 5, listAdmin.toString( ) );
            assertTrue( listFront.get( 0 ).contains( "lutece.prod.url" ) && listFront.get( 0 ).contains( "lutece.security.allowedHosts" ) );
            assertTrue( listAdmin.get( 0 ).contains( "lutece.admin.prod.url" ) && listAdmin.get( 0 ).contains( "lutece.security.allowedHosts" ) );
            assertTrue( capture.getErrors( ).stream( ).noneMatch( s -> s.contains( "other.example.test" ) ), "the host is not written" );
        }
        finally
        {
            clearUrls( );
        }
    }

    private static MockHttpServletRequest newRequest( String strHost, String strServletPath )
    {
        // no current request: only the one of the parameter is used
        LocalVariables.setLocal( null, null, null );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addHeader( "Host", strHost );
        request.setServletPath( strServletPath );

        return request;
    }

    private static void clearUrls( )
    {
        System.clearProperty( "lutece.base.url" );
        System.clearProperty( "lutece.prod.url" );
        System.clearProperty( "lutece.admin.prod.url" );
        System.clearProperty( "lutece.security.allowedHosts" );
        System.clearProperty( "virtualHostKeys" );
        System.clearProperty( "virtualHostKey.parameterName" );
        System.clearProperty( "virtualHost.two.baseUrl" );
    }
}
