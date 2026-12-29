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
package fr.paris.lutece.portal.util.mvc.binding;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Map;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.web.LocalVariables;
import fr.paris.lutece.portal.util.mvc.commons.annotations.RequestParam;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;

/**
 * An entry of a map parameter that cannot be converted gives a binding error, as the other parameters do
 */
public class RequestParamMapTest extends LuteceTestCase
{
    /**
     * A method of a controller
     *
     * @param mapQuantities
     *            the map parameter
     */
    public void doSave( @RequestParam( "quantity" ) Map<String, Integer> mapQuantities )
    {
        // only its signature is used
    }

    @Test
    public void testInvalidEntryGivesAnError( ) throws Exception
    {
        ResolverResult<?> result = resolve( "3", "many" );

        assertNotNull( result.getErrors( ) );
        assertEquals( 1, result.getErrors( ).size( ) );
        assertEquals( Map.of( "a", 3 ), result.getValue( ) );
    }

    @Test
    public void testValidEntries( ) throws Exception
    {
        assertEquals( Map.of( "a", 3, "b", 4 ), resolve( "3", "4" ).getValue( ) );
    }

    @Test
    public void testEntriesWithoutTheNameAlone( ) throws Exception
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( "quantity.a", "3" );
        assertEquals( Map.of( "a", 3 ), resolve( request ).getValue( ) );
    }

    @Test
    public void testNameAloneGivesAnEmptyMap( ) throws Exception
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( "quantity", "all" );
        assertEquals( Map.of( ), resolve( request ).getValue( ) );
    }

    @Test
    public void testRequiredMapWithoutEntry( )
    {
        assertThrows( MissingRequestValueException.class, ( ) -> resolve( new MockHttpServletRequest( ) ) );
    }

    private static ResolverResult<?> resolve( MockHttpServletRequest request ) throws Exception
    {
        LocalVariables.setLocal( null, request, null );
        try
        {
            return new RequestParamResolver( ).resolve( request, RequestParamMapTest.class.getMethod( "doSave", Map.class ).getParameters( ) [0] );
        }
        finally
        {
            LocalVariables.remove( );
        }
    }

    private static ResolverResult<?> resolve( String strA, String strB ) throws Exception
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( "quantity", "all" );
        request.setParameter( "quantity.a", strA );
        request.setParameter( "quantity.b", strB );
        return resolve( request );
    }
}
