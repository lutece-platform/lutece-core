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
package fr.paris.lutece.portal.service.search;

import java.text.ParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpServletRequest;

import org.apache.commons.collections.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.ArrayUtils;
import org.apache.lucene.document.DateTools;
import org.apache.lucene.document.DateTools.Resolution;
import org.apache.lucene.document.Document;
import org.apache.lucene.index.DirectoryReader;
import org.apache.lucene.index.IndexNotFoundException;
import org.apache.lucene.index.IndexReader;
import org.apache.lucene.index.Term;
import org.apache.lucene.queryparser.classic.QueryParser;
import org.apache.lucene.queryparser.classic.QueryParserBase;
import org.apache.lucene.search.BooleanClause;
import org.apache.lucene.search.BooleanQuery;
import org.apache.lucene.search.IndexSearcher;
import org.apache.lucene.search.MatchNoDocsQuery;
import org.apache.lucene.search.Query;
import org.apache.lucene.search.ScoreDoc;
import org.apache.lucene.search.TermQuery;
import org.apache.lucene.search.TermRangeQuery;
import org.apache.lucene.search.TopDocs;
import org.apache.lucene.store.Directory;
import org.apache.lucene.util.BytesRef;

import fr.paris.lutece.portal.business.page.Page;
import fr.paris.lutece.portal.service.security.LuteceUser;
import fr.paris.lutece.portal.service.security.SecurityService;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.portal.service.util.AppPropertiesService;
import fr.paris.lutece.portal.service.util.RepeatedErrorLog;
import fr.paris.lutece.util.date.DateUtil;

/**
 * LuceneSearchEngine
 */
@ApplicationScoped
@Named( "searchEngine" )
public class LuceneSearchEngine implements SearchEngine
{
    private static final Logger LOGGER = LogManager.getLogger( );
    private static final RepeatedErrorLog DATE_ERRORS = new RepeatedErrorLog( LOGGER );
    private static final RepeatedErrorLog SEARCH_FAILURES = new RepeatedErrorLog( LOGGER );
    private static final String KEY_SEARCH = "search";
    private static final String KEY_NO_INDEX = "noIndex";
    public static final int MAX_RESPONSES = 1000000;
    private static final String PROPERTY_MAX_RESULTS = "lutece.search.maxResults";
    private static final int DEFAULT_MAX_RESULTS = 1000;
    private static final String PARAMETER_TYPE_FILTER = "type_filter";
    private static final String PARAMETER_DATE_AFTER = "date_after";
    private static final String PARAMETER_DATE_BEFORE = "date_before";
    private static final String PARAMETER_TAG_FILTER = "tag_filter";
    private static final String PARAMETER_DEFAULT_OPERATOR = "default_operator";
    private static final String PARAMETER_OPERATOR_AND = "AND";
    // The operators of the Lucene syntax, searched as words when the query is not valid
    private static final Pattern PATTERN_OPERATORS = Pattern.compile( "\\b(AND|OR|NOT)\\b" );

    /**
     * Return search results
     *
     * @param strQuery
     *            The search query
     * @param request
     *            The HTTP request
     * @return Results as a collection of SearchResult
     */
    public List<SearchResult> getSearchResults( String strQuery, HttpServletRequest request )
    {
        List<Query> listFilter = new ArrayList<>( );
        boolean bFilterResult = false;

        if ( SecurityService.isAuthenticationEnable( ) )
        {
            LuteceUser user = SecurityService.getInstance( ).getRegisteredUser( request );

            Query [ ] filtersRole = null;

            if ( user != null )
            {
                String [ ] userRoles = SecurityService.getInstance( ).getRolesByUser( user );

                if ( userRoles != null )
                {
                    filtersRole = new Query [ userRoles.length + 1];

                    for ( int i = 0; i < userRoles.length; i++ )
                    {
                        Query queryRole = new TermQuery( new Term( SearchItem.FIELD_ROLE, userRoles [i] ) );
                        filtersRole [i] = queryRole;
                    }
                }
                else
                {
                    bFilterResult = true;
                }
            }
            else
            {
                filtersRole = new Query [ 1];
            }

            if ( !bFilterResult )
            {
                Query queryRole = new TermQuery( new Term( SearchItem.FIELD_ROLE, Page.ROLE_NONE ) );
                filtersRole [filtersRole.length - 1] = queryRole;
                BooleanQuery.Builder booleanQueryBuilderRole = new BooleanQuery.Builder( );
                Arrays.asList( filtersRole ).stream( ).forEach( filterRole -> booleanQueryBuilderRole.add( filterRole, BooleanClause.Occur.SHOULD ) );

                listFilter.add( booleanQueryBuilderRole.build( ) );
            }
        }

        String [ ] typeFilter = request.getParameterValues( PARAMETER_TYPE_FILTER );
        String strDateAfter = request.getParameter( PARAMETER_DATE_AFTER );
        String strDateBefore = request.getParameter( PARAMETER_DATE_BEFORE );
        Query allFilter = buildFinalFilter( listFilter, strDateAfter, strDateBefore, typeFilter, request.getLocale( ) );

        String strTagFilter = request.getParameter( PARAMETER_TAG_FILTER );
        return search( strTagFilter, strQuery, allFilter, request, bFilterResult );
    }

    private Query buildFinalFilter( List<Query> listFilter, String strDateAfter, String strDateBefore, String [ ] typeFilter, Locale locale )
    {
        Query filterDate = createFilterDate( strDateAfter, strDateBefore, locale );
        if ( filterDate != null )
        {
            listFilter.add( filterDate );
        }

        Query filterType = createFilterType( typeFilter );
        if ( filterType != null )
        {
            listFilter.add( filterType );
        }

        Query allFilter = null;
        if ( CollectionUtils.isNotEmpty( listFilter ) )
        {
            BooleanQuery.Builder booleanQueryBuilder = new BooleanQuery.Builder( );
            for ( Query filter : listFilter )
            {
                booleanQueryBuilder.add( filter, BooleanClause.Occur.MUST );
            }
            allFilter = booleanQueryBuilder.build( );
        }
        return allFilter;
    }

    private Query createFilterType( String [ ] typeFilter )
    {
        if ( ArrayUtils.isNotEmpty( typeFilter ) && !typeFilter [0].equals( SearchService.TYPE_FILTER_NONE ) )
        {
            BooleanQuery.Builder booleanQueryBuilder = new BooleanQuery.Builder( );
            for ( int i = 0; i < typeFilter.length; i++ )
            {
                Query queryType = new TermQuery( new Term( SearchItem.FIELD_TYPE, typeFilter [i] ) );
                booleanQueryBuilder.add( queryType, BooleanClause.Occur.SHOULD );
            }
            return booleanQueryBuilder.build( );
        }
        return null;
    }

    private Query createFilterDate( String strDateAfter, String strDateBefore, Locale locale )
    {
        boolean bDateAfter = false;
        boolean bDateBefore = false;

        if ( StringUtils.isNotBlank( strDateAfter ) || StringUtils.isNotBlank( strDateBefore ) )
        {
            BytesRef strAfter = null;
            BytesRef strBefore = null;

            if ( StringUtils.isNotBlank( strDateAfter ) )
            {
                Date dateAfter = DateUtil.formatDate( strDateAfter, locale );
                if ( dateAfter != null )
                {
                    strAfter = new BytesRef( DateTools.dateToString( dateAfter, Resolution.DAY ) );
                    bDateAfter = true;
                }
            }

            if ( StringUtils.isNotBlank( strDateBefore ) )
            {
                Date dateBefore = DateUtil.formatDate( strDateBefore, locale );
                if ( dateBefore != null )
                {
                    strBefore = new BytesRef( DateTools.dateToString( dateBefore, Resolution.DAY ) );
                    bDateBefore = true;
                }
            }

            if ( !bDateAfter && !bDateBefore )
            {
                return null;
            }

            return new TermRangeQuery( SearchItem.FIELD_DATE, strAfter, strBefore, bDateAfter, bDateBefore );
        }
        return null;
    }

    /**
     * Searches the index. A query without words matches nothing: the index is then not opened, it may not exist yet (no indexing
     * done), which would log an error at each display of the empty search page.
     *
     * @param strTagFilter
     *            the tag filter
     * @param strQuery
     *            the query typed by the user
     * @param allFilter
     *            the filter of the results, or null
     * @param request
     *            the HTTP request
     * @param bFilterResult
     *            true if the results are filtered by the roles of the user
     * @return the results
     */
    private List<SearchResult> search( String strTagFilter, String strQuery, Query allFilter, HttpServletRequest request, boolean bFilterResult )
    {
        List<SearchItem> listResults = new ArrayList<>( );

        if ( StringUtils.isBlank( strQuery ) )
        {
            return convertList( listResults );
        }

        try ( Directory directory = IndexationService.getDirectoryIndex( ) ; IndexReader ir = DirectoryReader.open( directory ) ; )
        {
            IndexSearcher searcher = new IndexSearcher( ir );

            BooleanQuery.Builder bQueryBuilder = new BooleanQuery.Builder( );

            if ( StringUtils.isNotBlank( strTagFilter ) )
            {
                QueryParser parser = new QueryParser( SearchItem.FIELD_METADATA, IndexationService.getAnalyser( ) );

                String formatQuery = ( strQuery != null ) ? strQuery : "";

                Query queryMetaData = parseQuery( parser, formatQuery );
                bQueryBuilder.add( queryMetaData, BooleanClause.Occur.SHOULD );

                parser = new QueryParser( SearchItem.FIELD_SUMMARY, IndexationService.getAnalyser( ) );

                Query querySummary = parseQuery( parser, formatQuery );
                bQueryBuilder.add( querySummary, BooleanClause.Occur.SHOULD );
            }
            else
            {
                QueryParser parser = new QueryParser( SearchItem.FIELD_CONTENTS, IndexationService.getAnalyser( ) );

                String operator = request.getParameter( PARAMETER_DEFAULT_OPERATOR );

                if ( PARAMETER_OPERATOR_AND.equals( operator ) )
                {
                    parser.setDefaultOperator( QueryParserBase.AND_OPERATOR );
                }

                Query queryContent = parseQuery( parser, ( StringUtils.isNotBlank( strQuery ) ) ? strQuery : "" );
                bQueryBuilder.add( queryContent, BooleanClause.Occur.SHOULD );
            }

            Query query = bQueryBuilder.build( );

            if ( allFilter != null )
            {
                BooleanQuery.Builder bQueryBuilderWithFilter = new BooleanQuery.Builder( );
                bQueryBuilderWithFilter.add( allFilter, BooleanClause.Occur.FILTER );
                bQueryBuilderWithFilter.add( query, BooleanClause.Occur.MUST );
                query = bQueryBuilderWithFilter.build( );
            }

            // Get results documents
            // the number of documents loaded is bounded: the result list is paginated after the search
            TopDocs topDocs = searcher.search( query, Math.min( MAX_RESPONSES, Math.max( 1,
                    AppPropertiesService.getPropertyInt( PROPERTY_MAX_RESULTS, DEFAULT_MAX_RESULTS ) ) ) );
            ScoreDoc [ ] hits = topDocs.scoreDocs;

            for ( int i = 0; i < hits.length; i++ )
            {
                int docId = hits [i].doc;
                Document document = searcher.doc( docId );
                SearchItem si = new SearchItem( document );

                if ( ( !bFilterResult ) || ( si.getRole( ).equals( Page.ROLE_NONE ) )
                        || ( SecurityService.getInstance( ).isUserInRole( request, si.getRole( ) ) ) )
                {
                    listResults.add( si );
                }
            }
        }
        catch( org.apache.lucene.queryparser.classic.ParseException e )
        {
            // its message quotes what the visitor typed
            LOGGER.debug( "Query not valid, even searched as plain words" );
            throw new SearchEngineException( "The query is not valid", null, true );
        }
        catch( IndexNotFoundException e )
        {
            // the normal state of a new site, or of a new instance, before its first indexing
            SEARCH_FAILURES.warnWithoutException( KEY_NO_INDEX, "The index of the site is not built yet, the search is unavailable", e );
            throw new SearchEngineException( "The index of the site is not built yet", e, false );
        }
        catch( Exception e )
        {
            SEARCH_FAILURES.error( KEY_SEARCH, "The index of the site cannot be searched", e );
            throw new SearchEngineException( "The index of the site cannot be searched", e, false );
        }
        long lFailures = SEARCH_FAILURES.end( KEY_SEARCH ) + SEARCH_FAILURES.end( KEY_NO_INDEX );
        if ( lFailures > 0 )
        {
            LOGGER.info( "The index of the site is searched again after {} failure(s) on this instance", lFailures );
        }
        return convertList( listResults );
    }

    /**
     * Parses the query typed by the user. A query that is not valid in the Lucene syntax (a lone operator, a wildcard first, an unclosed
     * parenthesis...) is searched as plain words: its special characters are escaped and its operators become words.
     *
     * @param parser
     *            the query parser
     * @param strQuery
     *            the query typed by the user
     * @return the query
     * @throws org.apache.lucene.queryparser.classic.ParseException
     *             if even the plain words cannot be parsed
     */
    private Query parseQuery( QueryParser parser, String strQuery ) throws org.apache.lucene.queryparser.classic.ParseException
    {
        if ( StringUtils.isBlank( strQuery ) )
        {
            // A search without words (search page opened empty) matches nothing: the parser would throw on an empty string
            return new MatchNoDocsQuery( );
        }

        try
        {
            // a regular expression (/.../) is searched as words: a RegexpQuery typed by an anonymous visitor can be costly
            return parser.parse( strQuery.replace( "/", "\\/" ) );
        }
        catch( org.apache.lucene.queryparser.classic.ParseException e )
        {
            LOGGER.debug( "Query not valid in the Lucene syntax, searched as plain words" );

            return parser.parse( PATTERN_OPERATORS.matcher( QueryParserBase.escape( strQuery ) ).replaceAll( m -> m.group( ).toLowerCase( Locale.ROOT ) ) );
        }
    }

    /**
     * Convert a list of Lucene items into a list of generic search items
     * 
     * @param listSource
     *            The list of Lucene items
     * @return A list of generic search items
     */
    private List<SearchResult> convertList( List<SearchItem> listSource )
    {
        List<SearchResult> listDest = new ArrayList<>( );

        for ( SearchItem item : listSource )
        {
            SearchResult result = new SearchResult( );
            result.setId( item.getId( ) );

            // A document may be indexed without date (e.g. the HTML pages): its result has no date
            if ( StringUtils.isNotBlank( item.getDate( ) ) )
            {
                try
                {
                    result.setDate( DateTools.stringToDate( item.getDate( ) ) );
                }
                catch( ParseException e )
                {
                    // the title is not written: it may name a person
                    DATE_ERRORS.warnWithoutException( String.valueOf( item.getType( ) ), "A document of the type " + item.getType( ) + " has a wrong date in the index, it is shown without its date", e );
                }
            }

            result.setUrl( item.getUrl( ) );
            result.setTitle( item.getTitle( ) );
            result.setSummary( item.getSummary( ) );
            result.setType( item.getType( ) );
            listDest.add( result );
        }

        return listDest;
    }
}
