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

import java.util.List;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.util.http.SharedSession;
import jakarta.servlet.http.HttpSession;

/**
 * Simultaneous requests of one front office session when the user signs in
 */
public class ConcurrentRegisterUserTest extends LuteceTestCase
{
    private static final int ROUNDS = 20;

    /**
     * The same user registered by several requests: one new id
     */
    @Test
    public void testOneNewIdForSimultaneousRequests( ) throws Exception
    {
        for ( int i = 0; i < ROUNDS; i++ )
        {
            SharedSession session = new SharedSession( );

            List<Object> listResults = SharedSession.simultaneously( request -> register( request, "first" ), session );

            assertTrue( listResults.stream( ).allMatch( "first"::equals ), listResults.toString( ) );
            assertEquals( 1, session.renewals( ) );
            assertFalse( session.isFirstIdValid( ) );
            assertTrue( session.isStored( ) );
        }
    }

    /**
     * Another user registered in the same session: a new id, and the new user is in the session
     */
    @Test
    public void testAnotherUserInTheSameSession( ) throws Exception
    {
        for ( int i = 0; i < ROUNDS; i++ )
        {
            SharedSession session = new SharedSession( );
            register( session.request( ), "first" );

            List<Object> listResults = SharedSession.simultaneously( request -> register( request, "second" ), session );

            assertTrue( listResults.stream( ).allMatch( "second"::equals ), listResults.toString( ) );
            assertEquals( 2, session.renewals( ) );
            assertTrue( session.isStored( ) );
            assertEquals( "second", SecurityService.getInstance( ).getRegisteredUser( session.request( ) ).getName( ) );
        }
    }

    /**
     * The request finds no session: one is created, and the user is registered in it once it has its new id
     */
    @Test
    public void testSessionCreatedDuringTheSignIn( )
    {
        MockHttpServletRequest request = SharedSession.requestWithoutSession( "requested" );

        assertEquals( "first", register( request, "first" ) );

        assertNotEquals( "requested", request.getSession( false ).getId( ) );
    }

    /**
     * The user registered again, then removed, by another request of the session is read again
     */
    @Test
    public void testUserReadAgain( )
    {
        SharedSession session = new SharedSession( );
        SecurityService service = SecurityService.getInstance( );
        LuteceUser user = new MokeLuteceUser( "first", new MokeLuteceAuthentication( ) );
        LuteceUser loadedAgain = new MokeLuteceUser( "first", new MokeLuteceAuthentication( ) );
        service.registerUser( session.request( ), user );
        MockHttpServletRequest request = session.request( );
        assertSame( user, service.getRegisteredUser( request ) );

        service.registerUser( session.request( ), loadedAgain );
        assertSame( user, service.getRegisteredUser( request ), "read once per request" );
        assertSame( loadedAgain, service.getRegisteredUserAgain( request ) );
        assertSame( loadedAgain, service.getRegisteredUser( request ), "the user read again is kept for the request" );

        service.unregisterUser( session.request( ) );
        assertNull( service.getRegisteredUserAgain( request ) );
        assertNull( service.getRegisteredUser( request ) );
    }

    /**
     * Reading the user again does not create a session
     */
    @Test
    public void testUserReadAgainWithoutSession( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );

        assertNull( SecurityService.getInstance( ).getRegisteredUserAgain( request ) );
        assertNull( request.getSession( false ) );
    }

    /**
     * Without a new id, the user is not registered
     */
    @Test
    public void testUserNotRegisteredWithoutNewId( )
    {
        SharedSession session = new SharedSession( );
        MockHttpServletRequest request = new MockHttpServletRequest( )
        {
            private final HttpSession _session = session.request( ).getSession( );

            @Override
            public HttpSession getSession( boolean bCreate )
            {
                return _session;
            }

            @Override
            public String getRequestedSessionId( )
            {
                return session.id( );
            }

            @Override
            public String changeSessionId( )
            {
                return session.id( );
            }
        };

        assertThrows( IllegalStateException.class, ( ) -> register( request, "first" ) );

        assertNull( SecurityService.getInstance( ).getRegisteredUser( session.request( ) ) );
    }

    private static Object register( MockHttpServletRequest request, String strName )
    {
        // read before the user is registered, as the pages do
        SecurityService.getInstance( ).getRegisteredUser( request );
        SecurityService.getInstance( ).registerUser( request, new MokeLuteceUser( strName, new MokeLuteceAuthentication( ) ) );
        return SecurityService.getInstance( ).getRegisteredUser( request ).getName( );
    }
}
