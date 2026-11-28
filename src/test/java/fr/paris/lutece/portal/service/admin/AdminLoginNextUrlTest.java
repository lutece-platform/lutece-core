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
 * The page asked before the back office login is kept only when read by GET, encoded, without its security tokens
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
    public void testGetKeptEncodedWithoutTokens( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setMethod( "GET" );
        request.addParameter( "id_user", "5" );
        request.addParameter( "name", "a&b=c#d" );
        request.addParameter( "token", "t0k" );
        request.addParameter( "_csrftoken", "t1k" );
        String strUrl = nextUrl( request );
        assertNotNull( (Object) strUrl );
        assertTrue( strUrl.contains( "id_user=5" ), strUrl );
        assertTrue( strUrl.contains( "name=a%26b%3Dc%23d" ), strUrl );
        assertFalse( strUrl.contains( "t0k" ) || strUrl.contains( "t1k" ), strUrl );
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
