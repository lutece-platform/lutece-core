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
package fr.paris.lutece.util.securityheader;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.business.securityheader.SecurityHeader;
import fr.paris.lutece.portal.business.securityheader.SecurityHeaderConfigItem;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;

/**
 * The value of a security header for an url pattern applies whatever the order and the encoding of the parameters
 */
public class SecurityHeaderUtilTest
{
    private static MockHttpServletRequest request( String strQuery )
    {
        return new MockHttpServletRequest( ) {
            @Override
            public String getServletPath( )
            {
                return "/jsp/site/Portal.jsp";
            }

            @Override
            public String getQueryString( )
            {
                return strQuery;
            }
        };
    }

    @Test
    public void testPatternMatchesWhateverTheOrderAndEncoding( )
    {
        SecurityHeaderConfigItem item = new SecurityHeaderConfigItem( );
        item.setUrlPattern( "/jsp/site/Portal.jsp?page=moncompte*" );
        item.setHeaderCustomValue( "strict" );
        SecurityHeader header = new SecurityHeader( );
        header.setValue( "default" );
        header.setSecurityHeaderConfigItemList( List.of( item ) );

        assertEquals( "strict", SecurityHeaderUtil.getSecurityHeaderValue( request( "page=moncompte" ), header ) );
        assertEquals( "strict", SecurityHeaderUtil.getSecurityHeaderValue( request( "x=1&page=moncompte" ), header ), "reordered" );
        assertEquals( "strict", SecurityHeaderUtil.getSecurityHeaderValue( request( "%70age=moncompte" ), header ), "encoded" );
        assertEquals( "default", SecurityHeaderUtil.getSecurityHeaderValue( request( "page=search" ), header ) );
        assertEquals( "default", SecurityHeaderUtil.getSecurityHeaderValue( request( null ), header ) );
    }
}
