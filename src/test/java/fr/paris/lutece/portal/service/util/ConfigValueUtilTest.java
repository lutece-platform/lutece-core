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
package fr.paris.lutece.portal.service.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Values of configuration properties injected as Optional&lt;String&gt; (LUT-36318)
 */
public class ConfigValueUtilTest
{
    /**
     * Missing, empty and blank values give the default value
     *
     * @param strValue
     *            the value, null for a missing property
     */
    @ParameterizedTest
    @NullSource
    @ValueSource( strings = {
            "", " ", "\t"
    } )
    public void testDefaultValue( String strValue )
    {
        Optional<String> value = Optional.ofNullable( strValue );
        assertTrue( ConfigValueUtil.getValue( value ).isEmpty( ) );
        assertEquals( "default", ConfigValueUtil.getValue( value, "default" ) );
        assertEquals( 7, ConfigValueUtil.getInt( value, "p", 7 ) );
        assertEquals( 8L, ConfigValueUtil.getLong( value, "p", 8L ) );
        assertTrue( ConfigValueUtil.getBoolean( value, true ) );
        assertFalse( ConfigValueUtil.getBoolean( value, false ) );
    }

    /**
     * Real values are kept, trimmed
     */
    @Test
    public void testRealValues( )
    {
        assertEquals( "value", ConfigValueUtil.getValue( Optional.of( " value " ), "default" ) );
        assertEquals( 12, ConfigValueUtil.getInt( Optional.of( " 12 " ), "p", 7 ) );
        assertEquals( -3L, ConfigValueUtil.getLong( Optional.of( "-3" ), "p", 8L ) );
        assertTrue( ConfigValueUtil.getBoolean( Optional.of( " YES " ), false ) );
        assertTrue( ConfigValueUtil.getBoolean( Optional.of( "1" ), false ) );
        assertFalse( ConfigValueUtil.getBoolean( Optional.of( "false" ), true ) );
        assertFalse( ConfigValueUtil.getBoolean( Optional.of( "0" ), true ) );
    }

    /**
     * A value that is not a number, or too big for an int: an error that names the property
     */
    @Test
    public void testInvalidNumber( )
    {
        IllegalArgumentException e = assertThrows( IllegalArgumentException.class, ( ) -> ConfigValueUtil.getInt( Optional.of( "abc" ), "my.property", 7 ) );
        assertTrue( e.getMessage( ).contains( "my.property" ) && e.getMessage( ).contains( "abc" ), e.getMessage( ) );
        assertThrows( IllegalArgumentException.class, ( ) -> ConfigValueUtil.getInt( Optional.of( "3000000000" ), "my.property", 7 ) );
        assertEquals( 3000000000L, ConfigValueUtil.getLong( Optional.of( "3000000000" ), "my.property", 7 ) );
    }
}
