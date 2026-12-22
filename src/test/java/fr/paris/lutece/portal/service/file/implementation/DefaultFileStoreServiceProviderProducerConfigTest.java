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
package fr.paris.lutece.portal.service.file.implementation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Services of the default file store provider when their property is missing, empty or blank: the services of the core configuration
 * (LUT-36318)
 */
public class DefaultFileStoreServiceProviderProducerConfigTest
{
    /**
     * Missing, empty and blank values give the service of the core configuration
     *
     * @param strValue
     *            the value, null for a missing property
     */
    @ParameterizedTest
    @NullSource
    @ValueSource( strings = {
            "", " "
    } )
    public void testDefaultService( String strValue )
    {
        assertEquals( "localDatabaseFileService", DefaultFileStoreServiceProviderProducer.getImplName( Optional.ofNullable( strValue ), "p",
                DefaultFileStoreServiceProviderProducer.DEFAULT_FILE_STORE_SERVICE ) );
        assertEquals( "defaultFileNoRBACService", DefaultFileStoreServiceProviderProducer.getImplName( Optional.ofNullable( strValue ), "p",
                DefaultFileStoreServiceProviderProducer.DEFAULT_RBAC_SERVICE ) );
        assertEquals( "defaultFileDownloadService", DefaultFileStoreServiceProviderProducer.getImplName( Optional.ofNullable( strValue ), "p",
                DefaultFileStoreServiceProviderProducer.DEFAULT_DOWNLOAD_SERVICE ) );
    }

    /**
     * A service given is kept, trimmed
     */
    @Test
    public void testConfiguredService( )
    {
        assertEquals( "myFileService", DefaultFileStoreServiceProviderProducer.getImplName( Optional.of( " myFileService " ), "p",
                DefaultFileStoreServiceProviderProducer.DEFAULT_FILE_STORE_SERVICE ) );
    }
}
