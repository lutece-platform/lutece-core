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
package fr.paris.lutece.portal.service.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.test.LuteceTestCase;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

/**
 * The authentication service chosen by its class (mylutece.authentication.class): the CDI bean of the class, with its dependencies, or a new instance when
 * the class is not a bean
 */
public class SecurityServiceAuthenticationClassTest extends LuteceTestCase
{
    private static final String PROPERTY_ENABLE = "mylutece.authentication.enable";
    private static final String PROPERTY_CLASS = "mylutece.authentication.class";

    private String _strEnable;
    private String _strClass;

    @BeforeEach
    public void saveProperties( )
    {
        _strEnable = System.getProperty( PROPERTY_ENABLE );
        _strClass = System.getProperty( PROPERTY_CLASS );
    }

    @AfterEach
    public void restoreProperties( ) throws Exception
    {
        restore( PROPERTY_ENABLE, _strEnable );
        restore( PROPERTY_CLASS, _strClass );
        SecurityService.init( );
    }

    private static void restore( String strKey, String strValue )
    {
        if ( strValue == null )
        {
            System.clearProperty( strKey );
        }
        else
        {
            System.setProperty( strKey, strValue );
        }
    }

    private static LuteceAuthentication initWithClass( Class<?> clazz ) throws Exception
    {
        System.setProperty( PROPERTY_ENABLE, "true" );
        System.setProperty( PROPERTY_CLASS, clazz.getName( ) );
        SecurityService.init( );

        return SecurityService.getInstance( ).getAuthenticationService( );
    }

    /**
     * The dependencies of a bean chosen by its class are injected
     */
    @Test
    public void testClassOfABean( ) throws Exception
    {
        LuteceAuthentication authentication = initWithClass( InjectedAuthentication.class );

        assertTrue( authentication instanceof InjectedAuthentication );
        assertEquals( "injected", authentication.getDoLoginUrl( ) );
    }

    /**
     * A class that is not a bean is instantiated, even when one of its subclasses is a bean
     */
    @Test
    public void testClassWithoutBean( ) throws Exception
    {
        LuteceAuthentication authentication = initWithClass( PlainAuthentication.class );

        assertSame( PlainAuthentication.class, authentication.getClass( ) );
        assertEquals( "not injected", authentication.getDoLoginUrl( ) );
    }

    /**
     * An authentication without scope: not a bean
     */
    public static class PlainAuthentication extends MokeLuteceAuthentication
    {
        @Inject
        private SecurityTokenHandler _dependency;

        @Override
        public String getDoLoginUrl( )
        {
            return ( _dependency != null ) ? "injected" : "not injected";
        }
    }

    /**
     * An authentication that is a bean
     */
    @ApplicationScoped
    public static class InjectedAuthentication extends PlainAuthentication
    {
    }
}
