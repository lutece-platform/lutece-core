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
package fr.paris.lutece.portal.service.admin;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import jakarta.servlet.RequestDispatcher;

/**
 * A refused back office request is logged as one line telling an invalid token from a missing right, with the requested path only
 */
public class AdminAccessDeniedLogTest extends LuteceTestCase
{
    @Test
    public void testKind( )
    {
        assertEquals( AdminAccessDeniedLog.KIND_INVALID_TOKEN, AdminAccessDeniedLog.kind( new AccessDeniedException( "Invalid security token" ) ) );
        assertEquals( AdminAccessDeniedLog.KIND_INVALID_TOKEN, AdminAccessDeniedLog.kind( new AdminTokenAccessDeniedException( "x" ) ) );
        assertEquals( AdminAccessDeniedLog.KIND_ACCESS_DENIED,
                AdminAccessDeniedLog.kind( new AccessDeniedException( "User x does not have CORE_USERS_MANAGEMENT" ) ) );
        assertEquals( AdminAccessDeniedLog.KIND_ACCESS_DENIED, AdminAccessDeniedLog.kind( null ) );
    }

    @Test
    public void testRequestedPathWithoutQueryString( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setAttribute( RequestDispatcher.ERROR_REQUEST_URI, "/lutece/jsp/admin/workgroup/DoRemoveWorkgroup.jsp" );
        assertEquals( "/lutece/jsp/admin/workgroup/DoRemoveWorkgroup.jsp", AdminAccessDeniedLog.getRequestedPath( request ) );

        MockHttpServletRequest forwarded = new MockHttpServletRequest( );
        forwarded.setAttribute( RequestDispatcher.FORWARD_REQUEST_URI, "/lutece/jsp/admin/search/ManageSearchIndexation.jsp" );
        assertEquals( "/lutece/jsp/admin/search/ManageSearchIndexation.jsp", AdminAccessDeniedLog.getRequestedPath( forwarded ) );
    }

    @Test
    public void testLogWithoutUser( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setMethod( "POST" );
        AdminAccessDeniedLog.log( request, new AccessDeniedException( "Invalid security token" ) );
        AdminAccessDeniedLog.log( request, null );
    }
}
