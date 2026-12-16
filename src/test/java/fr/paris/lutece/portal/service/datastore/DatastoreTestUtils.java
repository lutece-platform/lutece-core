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
package fr.paris.lutece.portal.service.datastore;

import java.util.HashMap;
import java.util.Map;

import fr.paris.lutece.util.ReferenceItem;

/**
 * Saves and restores the datastore values of a prefix around a test: the values a test changes, adds or removes are put back as they were.
 */
public final class DatastoreTestUtils
{
    private DatastoreTestUtils( )
    {
    }

    /**
     * Saves the values whose key starts with the prefix.
     *
     * @param strPrefix
     *            the prefix
     * @return the values by key
     */
    public static Map<String, String> save( String strPrefix )
    {
        Map<String, String> mapValues = new HashMap<>( );
        for ( ReferenceItem item : DatastoreService.getDataByPrefix( strPrefix ) )
        {
            mapValues.put( item.getCode( ), item.getName( ) );
        }
        return mapValues;
    }

    /**
     * Puts back the values saved: the keys added since are removed, the keys changed or removed get their value back.
     *
     * @param strPrefix
     *            the prefix given to {@link #save(String)}
     * @param mapSaved
     *            the values saved
     */
    public static void restore( String strPrefix, Map<String, String> mapSaved )
    {
        Map<String, String> mapCurrent = save( strPrefix );
        for ( String strKey : mapCurrent.keySet( ) )
        {
            if ( !mapSaved.containsKey( strKey ) )
            {
                DatastoreService.removeData( strKey );
            }
        }
        for ( Map.Entry<String, String> entry : mapSaved.entrySet( ) )
        {
            if ( !entry.getValue( ).equals( mapCurrent.get( entry.getKey( ) ) ) )
            {
                DatastoreService.setDataValue( entry.getKey( ), entry.getValue( ) );
            }
        }
    }
}
