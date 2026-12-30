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
package fr.paris.lutece.portal.web.user;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.test.mocks.MockHttpServletResponse;

/**
 * Page of the back office asked with an expired session: kept for after the login, as without any session
 */
public class AuthenticationFilterExpiredSessionTest extends LuteceTestCase
{
    @Test
    public void testPageKept( ) throws Exception
    {
        String strUrl = filter( new ExpiredSessionRequest( ) );

        assertNotNull( (Object) strUrl );
        assertTrue( strUrl.endsWith( "ManageUsers.jsp?id_user=5" ), strUrl );
    }

    @Test
    public void testAddressWithATokenNotKept( ) throws Exception
    {
        ExpiredSessionRequest request = new ExpiredSessionRequest( );
        request.addParameter( "token", "t0k" );

        assertNull( filter( request ) );
    }

    private static String filter( ExpiredSessionRequest request ) throws Exception
    {
        new AuthenticationFilter( ).doFilter( request, new MockHttpServletResponse( ), ( req, resp ) -> fail( "the page is served without a login" ) );
        return (String) request.getSession( true ).getAttribute( "luteceAdminLoginNextUrl" );
    }

    /**
     * Request with the cookie of a session that no longer exists
     */
    private static class ExpiredSessionRequest extends MockHttpServletRequest
    {
        ExpiredSessionRequest( )
        {
            setMethod( "GET" );
            setRequestURI( "/lutece/jsp/admin/user/ManageUsers.jsp" );
            addParameter( "id_user", "5" );
        }

        @Override
        public String getRequestedSessionId( )
        {
            return "expired";
        }

        @Override
        public boolean isRequestedSessionIdValid( )
        {
            return false;
        }
    }
}
