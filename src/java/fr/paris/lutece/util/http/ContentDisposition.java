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
package fr.paris.lutece.util.http;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Builds the value of a Content-Disposition header from a file name chosen by a user: the name never breaks out of its parameter (quotes,
 * backslashes, line breaks and other control characters are replaced), and a non ASCII name is also given in the RFC 6266 form
 * (filename*=UTF-8''...).
 */
public final class ContentDisposition
{
    private static final String DEFAULT_NAME = "file";

    private ContentDisposition( )
    {
    }

    /**
     * @param strFileName
     *            the file name, may be null
     * @return the value of the header for an attachment
     */
    public static String attachment( String strFileName )
    {
        String strName = ( strFileName == null || strFileName.isBlank( ) ) ? DEFAULT_NAME : strFileName;
        StringBuilder sbAscii = new StringBuilder( );
        boolean bAscii = true;

        for ( int i = 0; i < strName.length( ); i++ )
        {
            char c = strName.charAt( i );

            if ( c < 0x20 || c == 0x7F || c == '"' || c == '\\' )
            {
                sbAscii.append( '_' );
            }
            else
                if ( c > 0x7E )
                {
                    sbAscii.append( '_' );
                    bAscii = false;
                }
                else
                {
                    sbAscii.append( c );
                }
        }

        StringBuilder sbValue = new StringBuilder( "attachment; filename=\"" ).append( sbAscii ).append( '"' );

        if ( !bAscii )
        {
            String strClean = strName.replaceAll( "[\\x00-\\x1F\\x7F]", "_" );
            sbValue.append( "; filename*=UTF-8''" ).append( URLEncoder.encode( strClean, StandardCharsets.UTF_8 ).replace( "+", "%20" ) );
        }

        return sbValue.toString( );
    }
}
