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
package fr.paris.lutece.portal.service.file;

import java.io.InputStream;
import fr.paris.lutece.portal.business.file.File;

import fr.paris.lutece.portal.service.upload.MultipartItem;

public interface IFileStoreService
{

    public default boolean healthCheck( )
    {
        // default
        return true;
    }

    /**
     * {@inheritDoc}
     */
    String storeFile( File file, String strProviderName ) throws FileServiceException;

    /**
     * {@inheritDoc}
     */
    File getFile( String strKey, String strProviderName ) throws FileServiceException;

    /**
     * {@inheritDoc}
     */
    void delete( String strKey );

    /**
     * Delete a file on behalf of a provider. A service that keeps with each file the name of the provider that stored it only deletes
     * the files of that provider. By default the file is deleted whatever its provider.
     * 
     * @param strKey
     *            the key of the file
     * @param strProviderName
     *            the name of the provider that asks for the deletion
     */
    default void delete( String strKey, String strProviderName )
    {
        delete( strKey );
    }

    /**
     * {@inheritDoc}
     */
    fr.paris.lutece.portal.business.file.File getFileMetaData( String strKey, String strProviderName );

    /**
     * {@inheritDoc}
     */
    String storeBytes( byte [ ] blob, String strProviderName );

    /**
     * {@inheritDoc}
     */
    String storeInputStream( InputStream inputStream, String strProviderName );

    /**
     * {@inheritDoc}
     */
    String storeFileItem( MultipartItem fileItem, String strProviderName );

    /**
     * {@inheritDoc}
     */
    InputStream getInputStream( String strKey, String strProviderName );
}
