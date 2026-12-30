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
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNERS OR CONTRIBUTORS BE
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
package fr.paris.lutece.portal.service.admin;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;

/**
 * The page asked before the back office login is kept only when it is a page read by GET, without a security token
 */
public class AdminLoginNextUrlTest extends LuteceTestCase
{
    private static String nextUrl( MockHttpServletRequest request )
    {
        AdminAuthenticationService.getInstance( ).setLoginNextUrl( request );
        return (String) request.getSession( true ).getAttribute( "luteceAdminLoginNextUrl" );
    }

    @Test
    public void testPostNotKept( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setMethod( "POST" );
        request.addParameter( "password", "secret" );
        assertNull( nextUrl( request ), "a form posted is not kept" );
    }

    @Test
    public void testGetKeptEncoded( )
    {
        MockHttpServletRequest request = get( );
        request.addParameter( "id_user", "5" );
        request.addParameter( "name", "a&b=c#d" );
        String strUrl = nextUrl( request );
        assertNotNull( (Object) strUrl );
        assertTrue( strUrl.contains( "id_user=5" ), strUrl );
        assertTrue( strUrl.contains( "name=a%26b%3Dc%23d" ), strUrl );
    }

    /**
     * The token would be refused after the login: the address is not kept
     */
    @Test
    public void testAddressWithATokenNotKept( )
    {
        for ( String strToken : new String [ ] { "token", "_csrftoken" } )
        {
            MockHttpServletRequest request = get( );
            request.addParameter( "id_user", "5" );
            request.addParameter( strToken, "t0k" );
            assertNull( nextUrl( request ), strToken );
        }
    }

    /**
     * Only the address of a page is kept, not the one of a request sent in the background, which leaves the address already kept as it is
     */
    @Test
    public void testOnlyPagesKept( )
    {
        assertNotNull( (Object) nextUrl( get( "Sec-Fetch-Dest", "document" ) ) );
        assertNotNull( (Object) nextUrl( get( "Accept", "text/html,application/xhtml+xml,*/*;q=0.8" ) ) );
        assertNull( nextUrl( get( "Sec-Fetch-Dest", "empty", "Accept", "text/html" ) ) );
        assertNull( nextUrl( get( "Sec-Fetch-Dest", "iframe" ) ) );
        assertNull( nextUrl( get( "X-Requested-With", "XMLHttpRequest" ) ) );
        assertNull( nextUrl( get( "Accept", "*/*" ) ) );

        MockHttpServletRequest request = get( "Accept", "*/*" );
        request.getSession( true ).setAttribute( "luteceAdminLoginNextUrl", "/first" );
        assertEquals( "/first", nextUrl( request ) );

        // same for an address with a token, as for a form posted: the page asked first is opened after the login
        request = get( );
        request.addParameter( "token", "t0k" );
        request.getSession( true ).setAttribute( "luteceAdminLoginNextUrl", "/first" );
        assertEquals( "/first", nextUrl( request ) );
    }

    /**
     * An address read by the browser as the one of another host is not kept
     */
    @Test
    public void testAddressOfAnotherHostNotKept( )
    {
        for ( String strStart : new String [ ] { "//", "/\\" } )
        {
            MockHttpServletRequest request = get( );
            request.setRequestURI( strStart + "other.host/jsp/admin/AdminMenu.jsp" );
            assertNull( nextUrl( request ), strStart );
        }
    }

    private static MockHttpServletRequest get( String... headers )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setMethod( "GET" );
        request.setRequestURI( "/lutece/jsp/admin/user/ManageUsers.jsp" );
        for ( int i = 0; i < headers.length; i += 2 )
        {
            request.addHeader( headers [i], headers [i + 1] );
        }
        return request;
    }

    @Test
    public void testTooLongNotKeptWithItsParameters( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setMethod( "GET" );
        request.addParameter( "q", "x".repeat( 5000 ) );
        String strUrl = nextUrl( request );
        assertFalse( strUrl != null && strUrl.contains( "xxxx" ), "parameters dropped" );
    }
}
