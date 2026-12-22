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
package fr.paris.lutece.util.beanvalidation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.test.LuteceTestCase;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.constraints.NotEmpty;

/**
 * Field names of the validation messages
 */
public class ValidationErrorUtilTest extends LuteceTestCase
{
    private static final String PREFIX_WITH_KEYS = "portal.securityheader.model.entity.securityheader.attribute.";
    private static final String PREFIX_WITHOUT_KEYS = "portal.securityheader.model.entity.unknown.attribute.";

    /**
     * A bean with one mandatory field
     */
    public static class NamedBean
    {
        @NotEmpty( message = "{0}" )
        private String _strName;

        public String getName( )
        {
            return _strName;
        }

        public void setName( String strName )
        {
            _strName = strName;
        }
    }

    private static ConstraintViolation<NamedBean> getViolation( )
    {
        Set<ConstraintViolation<NamedBean>> setViolations = BeanValidationUtil.validate( new NamedBean( ) );
        assertEquals( 1, setViolations.size( ) );

        return setViolations.iterator( ).next( );
    }

    private static DefaultValidationErrorConfig getConfig( String strPrefix )
    {
        DefaultValidationErrorConfig config = new DefaultValidationErrorConfig( );
        config.setFieldKeysPrefix( strPrefix );

        return config;
    }

    @Test
    public void testFieldnameWithPrefixIsTranslated( )
    {
        ConstraintViolation<NamedBean> violation = getViolation( );

        assertEquals( "Name", ValidationErrorUtil.getFieldname( violation, getConfig( PREFIX_WITH_KEYS ), Locale.ENGLISH ) );
        assertEquals( "Nom", ValidationErrorUtil.getFieldname( violation, getConfig( PREFIX_WITH_KEYS ), Locale.FRENCH ) );

        // the rendered message of the error, the field name being the {0} argument of the message
        List<ValidationError> listErrors = BeanValidationUtil.validate( new NamedBean( ), Locale.FRENCH, PREFIX_WITH_KEYS );
        assertEquals( 1, listErrors.size( ) );
        assertEquals( "Nom", listErrors.get( 0 ).getMessage( ) );
    }

    @Test
    public void testFieldnameWithPrefixAndMissingKeyShowsTheKey( )
    {
        assertEquals( "[" + PREFIX_WITHOUT_KEYS + "name]", ValidationErrorUtil.getFieldname( getViolation( ), getConfig( PREFIX_WITHOUT_KEYS ), Locale.ENGLISH ) );
    }

    @Test
    public void testFieldnameWithoutPrefixShowsThePath( )
    {
        // no prefix (e.g. the validation of the parameters of an MVC action): the path is not looked up, the rendered value is unchanged
        assertEquals( "[name]", ValidationErrorUtil.getFieldname( getViolation( ), getConfig( "" ), Locale.ENGLISH ) );

        List<ValidationError> listErrors = BeanValidationUtil.validate( new NamedBean( ), Locale.ENGLISH, "" );
        assertTrue( listErrors.get( 0 ).getMessage( ).equals( "[name]" ), listErrors.get( 0 ).getMessage( ) );
    }
}
