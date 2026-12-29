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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.apache.logging.log4j.Level;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.portal.service.admin.AdminAccessDeniedLog;
import fr.paris.lutece.portal.service.init.LogCapture;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;

/**
 * The form of the lines of the refused requests
 */
public class SecurityRefusalLogTest extends LuteceTestCase
{
    private static final String LOGGER_NAME = "lutece.security";

    private static MockHttpServletRequest request( String strIp )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( )
        {
            @Override
            public String getRemoteAddr( )
            {
                return strIp;
            }
        };
        request.setMethod( "POST" );
        return request;
    }

    @Test
    public void testForm( )
    {
        try ( LogCapture log = new LogCapture( LOGGER_NAME ) )
        {
            SecurityRefusalLog.log( SecurityRefusalLog.EVENT_LOGIN_FAILED, SecurityRefusalLog.REASON_ACCOUNT_LOCKED, "adm.junit", request( "203.0.113.7" ), "AdminLogin" );
            SecurityRefusalLog.log( SecurityRefusalLog.EVENT_ACCESS_DENIED, SecurityRefusalLog.REASON_NOT_ALLOWED, null, request( "2001:db8::1" ), " " );
            SecurityRefusalLog.log( "a.b", "c", null, null, null );

            assertEquals( List.of( "Request refused: event=login.failed reason=account_locked account=adm.junit ip=203.0.113.7 target=AdminLogin",
                    "Request refused: event=access.denied reason=not_allowed account=- ip=2001:db8::1 target=-",
                    "Request refused: event=a.b reason=c account=- ip=- target=-" ), log.messages( Level.WARN ) );
        }
    }

    /**
     * A value never adds a line nor a key
     */
    @Test
    public void testValuesKeepTheForm( )
    {
        try ( LogCapture log = new LogCapture( LOGGER_NAME ) )
        {
            SecurityRefusalLog.log( "e", "r", "a b\nip=1.2.3.4", request( "<script>" ), "t\r\nRequest refused: event=x" );
            assertEquals( List.of( "Request refused: event=e reason=r account=a_b?ip?1.2.3.4 ip=invalid target=t??Request_refused:_event?x" ), log.messages( Level.WARN ) );
        }

        assertEquals( 200, SecurityRefusalLog.value( "x".repeat( 5000 ) ).length( ) );
    }

    @Test
    public void testInvalidToken( )
    {
        assertTrue( SecurityRefusalLog.isInvalidToken( new AccessDeniedException( "Invalid security token" ) ) );
        assertFalse( SecurityRefusalLog.isInvalidToken( new AccessDeniedException( "other" ) ) );
        assertFalse( SecurityRefusalLog.isInvalidToken( null ) );
    }

    /**
     * A refusal of the back office gives one line, without the message of the exception
     */
    @Test
    public void testBackOfficeRefusal( )
    {
        MockHttpServletRequest request = request( "203.0.113.7" );
        request.setAttribute( jakarta.servlet.RequestDispatcher.ERROR_REQUEST_URI, "/lutece/jsp/admin/user/ManageUsers.jsp" );

        try ( LogCapture log = new LogCapture( LOGGER_NAME ) )
        {
            AdminAccessDeniedLog.log( request, new AccessDeniedException( "User junit-secret may not manage the page" ) );
            assertEquals( List.of( "Request refused: event=access.denied reason=not_allowed account=- ip=203.0.113.7 target=/lutece/jsp/admin/user/ManageUsers.jsp" ),
                    log.messages( Level.WARN ) );
        }
    }
}
