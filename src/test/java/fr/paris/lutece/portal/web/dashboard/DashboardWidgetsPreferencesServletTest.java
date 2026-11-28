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
package fr.paris.lutece.portal.web.dashboard;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;

/**
 * The preferences of the dashboard widgets are written only by a JSON request of the same origin
 */
public class DashboardWidgetsPreferencesServletTest extends LuteceTestCase
{
    private static MockHttpServletRequest request( String strContentType, String strOrigin )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( ) {
            @Override
            public String getContentType( )
            {
                return strContentType;
            }
        };
        request.addHeader( "Host", "bo.example.test" );
        if ( strOrigin != null )
        {
            request.addHeader( "Origin", strOrigin );
        }
        return request;
    }

    @Test
    public void testSameOriginJsonRequest( )
    {
        assertTrue( DashboardWidgetsPreferencesServlet.isSameOriginJsonRequest( request( "application/json", null ) ) );
        assertTrue( DashboardWidgetsPreferencesServlet.isSameOriginJsonRequest( request( "application/json;charset=UTF-8", "https://bo.example.test" ) ) );
        assertFalse( DashboardWidgetsPreferencesServlet.isSameOriginJsonRequest( request( "text/plain", null ) ), "form content type" );
        assertFalse( DashboardWidgetsPreferencesServlet.isSameOriginJsonRequest( request( "application/x-www-form-urlencoded", null ) ) );
        assertFalse( DashboardWidgetsPreferencesServlet.isSameOriginJsonRequest( request( null, null ) ) );
        assertFalse( DashboardWidgetsPreferencesServlet.isSameOriginJsonRequest( request( "application/json", "https://evil.example.test" ) ),
                "other origin" );
    }
}
