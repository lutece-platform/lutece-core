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
package fr.paris.lutece.portal.service.util;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Reads the values of configuration properties injected as {@code Optional<String>}.
 * <p>
 * MicroProfile Config takes a property given an empty value (configDropins or environment variable, empty entry of a Kubernetes ConfigMap) for a
 * missing property: injected as a String, a number or a boolean, it makes the deployment fail (SRCFG00040), even with a defaultValue. Injected as
 * an {@code Optional<String>}, it is empty, and these methods give the default value for an empty or blank value, as for a missing one
 * (LUT-36274, LUT-36318).
 * </p>
 */
public final class ConfigValueUtil
{
    private static final Set<String> TRUE_VALUES = Set.of( "true", "1", "yes", "y", "on" );

    /**
     * Private constructor
     */
    private ConfigValueUtil( )
    {
    }

    /**
     * Gives the value of a property, trimmed, empty if the property is missing, empty or blank
     *
     * @param configured
     *            the injected value
     * @return the value, empty if there is none
     */
    public static Optional<String> getValue( Optional<String> configured )
    {
        return configured.map( String::trim ).filter( strValue -> !strValue.isEmpty( ) );
    }

    /**
     * Gives the value of a property, trimmed, or the default value if the property is missing, empty or blank
     *
     * @param configured
     *            the injected value
     * @param strDefault
     *            the default value
     * @return the value
     */
    public static String getValue( Optional<String> configured, String strDefault )
    {
        return getValue( configured ).orElse( strDefault );
    }

    /**
     * Gives the integer value of a property, or the default value if the property is missing, empty or blank
     *
     * @param configured
     *            the injected value
     * @param strProperty
     *            the name of the property, for the error message
     * @param nDefault
     *            the default value
     * @return the value
     * @throws IllegalArgumentException
     *             if the value is not an integer
     */
    public static int getInt( Optional<String> configured, String strProperty, int nDefault )
    {
        return (int) getLong( configured, strProperty, nDefault, Integer.MIN_VALUE, Integer.MAX_VALUE );
    }

    /**
     * Gives the long value of a property, or the default value if the property is missing, empty or blank
     *
     * @param configured
     *            the injected value
     * @param strProperty
     *            the name of the property, for the error message
     * @param lDefault
     *            the default value
     * @return the value
     * @throws IllegalArgumentException
     *             if the value is not an integer
     */
    public static long getLong( Optional<String> configured, String strProperty, long lDefault )
    {
        return getLong( configured, strProperty, lDefault, Long.MIN_VALUE, Long.MAX_VALUE );
    }

    /**
     * Gives the boolean value of a property, or the default value if the property is missing, empty or blank. As MicroProfile Config: true, 1,
     * yes, y and on, in any case, are true; any other value is false.
     *
     * @param configured
     *            the injected value
     * @param bDefault
     *            the default value
     * @return the value
     */
    public static boolean getBoolean( Optional<String> configured, boolean bDefault )
    {
        return getValue( configured ).map( strValue -> TRUE_VALUES.contains( strValue.toLowerCase( Locale.ROOT ) ) ).orElse( bDefault );
    }

    private static long getLong( Optional<String> configured, String strProperty, long lDefault, long lMin, long lMax )
    {
        Optional<String> value = getValue( configured );
        if ( value.isEmpty( ) )
        {
            return lDefault;
        }
        try
        {
            long lValue = Long.parseLong( value.get( ) );
            if ( lValue < lMin || lValue > lMax )
            {
                throw new NumberFormatException( );
            }
            return lValue;
        }
        catch( NumberFormatException e )
        {
            throw new IllegalArgumentException( "The configuration property '" + strProperty + "' must be an integer, or empty for its default value "
                    + lDefault + ": '" + value.get( ) + "'", e );
        }
    }
}
