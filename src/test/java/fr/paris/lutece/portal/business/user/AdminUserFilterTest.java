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
package fr.paris.lutece.portal.business.user;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.util.url.UrlItem;

/**
 * Search filter of the users read from the request
 */
public class AdminUserFilterTest extends LuteceTestCase
{
    private static final int NO_FILTER = -1;

    private static AdminUserFilter filter( String... parameters )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( "search_is_search", "true" );
        for ( int i = 0; i < parameters.length; i += 2 )
        {
            request.addParameter( parameters [i], parameters [i + 1] );
        }
        AdminUserFilter filter = new AdminUserFilter( );
        assertTrue( filter.setAdminUserFilter( request ) );
        return filter;
    }

    /**
     * A search does not filter on the parameters it does not have, and its URL can be built
     */
    @Test
    public void testMissingParameters( )
    {
        AdminUserFilter filter = filter( );

        assertEquals( "", filter.getAccessCode( ) );
        assertEquals( "", filter.getFirstName( ) );
        assertEquals( "", filter.getLastName( ) );
        assertEquals( "", filter.getEmail( ) );
        UrlItem url = new UrlItem( "ManageUsers.jsp" );
        filter.setUrlAttributes( url );
        assertTrue( url.getUrl( ).contains( "search_is_search=true" ), url.getUrl( ) );
        assertEquals( NO_FILTER, filter.getStatus( ) );
        assertEquals( NO_FILTER, filter.getUserLevel( ) );
    }

    @Test
    public void testInvalidStatusAndLevelDoNotFilter( )
    {
        for ( String strValue : new String [ ] { "", "noValue", "abc", "1.5", "99999999999" } )
        {
            AdminUserFilter filter = filter( "search_status", strValue, "search_user_level", strValue );

            assertEquals( NO_FILTER, filter.getStatus( ), strValue );
            assertEquals( NO_FILTER, filter.getUserLevel( ), strValue );
        }
    }

    @Test
    public void testLevelZeroIsAFilter( )
    {
        AdminUserFilter filter = filter( "search_status", "0", "search_user_level", "0" );

        assertEquals( 0, filter.getStatus( ) );
        assertEquals( 0, filter.getUserLevel( ) );
    }

    @Test
    public void testStatusAndLevel( )
    {
        AdminUserFilter filter = filter( "search_status", "1", "search_user_level", "2" );

        assertEquals( 1, filter.getStatus( ) );
        assertEquals( 2, filter.getUserLevel( ) );
    }
}
