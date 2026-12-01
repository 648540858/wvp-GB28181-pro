package com.genersoft.iot.vmp.gb28181.service.impl;

import com.genersoft.iot.vmp.conf.DynamicTask;
import com.genersoft.iot.vmp.gb28181.bean.CommonGBChannel;
import com.genersoft.iot.vmp.gb28181.controller.bean.Extent;
import com.genersoft.iot.vmp.gb28181.dao.CommonGBChannelMapper;
import com.genersoft.iot.vmp.gb28181.utils.VectorTileCatch;
import com.genersoft.iot.vmp.utils.TileUtils;
import no.ecc.vectortile.VectorTileDecoder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.DelayQueue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DefaultThinPublishTest {

    private VectorTileCatch vectorTileCatch;

    @BeforeEach
    void setUp() {
        vectorTileCatch = new VectorTileCatch();
        vectorTileCatch.start();
    }

    @AfterEach
    void tearDown() {
        vectorTileCatch.stop();
    }

    @Test
    void shouldPublishUnthinnedChannelsAtEveryZoomAfterRestart() {
        CommonGBChannel thinned = new CommonGBChannel();
        thinned.setGbId(1);
        thinned.setGbLongitude(107.17);
        thinned.setGbLatitude(26.17);
        thinned.setMapLevel(3);

        CommonGBChannel unthinned = new CommonGBChannel();
        unthinned.setGbId(2);
        unthinned.setGbLongitude(115.29);
        unthinned.setGbLatitude(39.96);

        List<CommonGBChannel> channels = Arrays.asList(thinned, unthinned);

        CommonGBChannelMapper mapper = mock(CommonGBChannelMapper.class);
        when(mapper.queryAllWithPosition()).thenReturn(channels);

        GbChannelServiceImpl service = new GbChannelServiceImpl();
        ReflectionTestUtils.setField(service, "commonGBChannelMapper", mapper);
        ReflectionTestUtils.setField(service, "vectorTileCatch", vectorTileCatch);

        service.onApplicationReady();

        assertTrue(vectorTileCatch.contains(VectorTileCatch.DEFAULT_ID));

        // 未抽稀通道在低层级、高层级都必须有瓦片
        for (int z : new int[]{0, 4, 7, 15, 18, 22}) {
            String key = key(unthinned.getGbLongitude(), unthinned.getGbLatitude(), z);
            assertNotNull(vectorTileCatch.getVectorTile(VectorTileCatch.DEFAULT_ID, key), "missing z=" + z);
        }

        // 已抽稀通道在对应层级及更高层级存在
        for (int z : new int[]{3, 7, 18}) {
            String key = key(thinned.getGbLongitude(), thinned.getGbLatitude(), z);
            assertNotNull(vectorTileCatch.getVectorTile(VectorTileCatch.DEFAULT_ID, key), "missing z=" + z);
        }

        @SuppressWarnings("unchecked")
        DelayQueue<?> delayQueue = (DelayQueue<?>) ReflectionTestUtils.getField(vectorTileCatch, "delayQueue");
        assertTrue(delayQueue.isEmpty(), "DEFAULT should not enter the expiration queue");
    }

    @Test
    void shouldRebuildDefaultFromDbAfterSave() {
        CommonGBChannel thinned = channel(1, 109.5, 35.5, 3);
        CommonGBChannel unthinned = channel(2, 115.29, 39.96, null);

        String previewId = "preview-id";
        vectorTileCatch.addSource(previewId, Arrays.asList(thinned));
        // 旧的DEFAULT瓦片，保存重建后应该被清掉
        vectorTileCatch.addVectorTile(VectorTileCatch.DEFAULT_ID, "stale_key", new byte[]{1});

        CommonGBChannelMapper mapper = mock(CommonGBChannelMapper.class);
        when(mapper.queryAllWithPosition()).thenReturn(Arrays.asList(thinned, unthinned));

        GbChannelServiceImpl service = new GbChannelServiceImpl();
        ReflectionTestUtils.setField(service, "commonGBChannelMapper", mapper);
        ReflectionTestUtils.setField(service, "vectorTileCatch", vectorTileCatch);

        service.saveThin(previewId);

        // 预览缓存被丢弃，旧DEFAULT被清空并按数据库重建
        assertFalse(vectorTileCatch.contains(previewId));
        assertNull(vectorTileCatch.getVectorTile(VectorTileCatch.DEFAULT_ID, "stale_key"));
        assertTrue(vectorTileCatch.contains(VectorTileCatch.DEFAULT_ID));

        for (int z : new int[]{0, 7, 18}) {
            String key = key(unthinned.getGbLongitude(), unthinned.getGbLatitude(), z);
            assertNotNull(vectorTileCatch.getVectorTile(VectorTileCatch.DEFAULT_ID, key), "missing z=" + z);
        }
        String thinnedKey = key(thinned.getGbLongitude(), thinned.getGbLatitude(), 3);
        assertNotNull(vectorTileCatch.getVectorTile(VectorTileCatch.DEFAULT_ID, thinnedKey));

        @SuppressWarnings("unchecked")
        DelayQueue<?> delayQueue = (DelayQueue<?>) ReflectionTestUtils.getField(vectorTileCatch, "delayQueue");
        assertTrue(delayQueue.isEmpty(), "preview should be removed from the expiration queue");
    }

    @Test
    void shouldNotShowPreviousThinningInPartialPreview() throws Exception {
        CommonGBChannel inExtent = channel(1, 109.5, 35.5, 5);
        CommonGBChannel outside = channel(2, 115.29, 39.96, 14);

        CommonGBChannelMapper mapper = mock(CommonGBChannelMapper.class);
        when(mapper.queryListInExtent(anyDouble(), anyDouble(), anyDouble(), anyDouble()))
                .thenReturn(Arrays.asList(inExtent));
        when(mapper.queryListOutExtent(anyDouble(), anyDouble(), anyDouble(), anyDouble()))
                .thenReturn(Arrays.asList(outside));

        DynamicTask dynamicTask = mock(DynamicTask.class);
        doAnswer(invocation -> {
            invocation.getArgument(1, Runnable.class).run();
            return null;
        }).when(dynamicTask).startDelay(anyString(), any(Runnable.class), anyInt());

        @SuppressWarnings("unchecked")
        RedisTemplate<String, Object> redisTemplate = mock(RedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, Object> valueOperations = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);

        GbChannelServiceImpl service = new GbChannelServiceImpl();
        ReflectionTestUtils.setField(service, "commonGBChannelMapper", mapper);
        ReflectionTestUtils.setField(service, "dynamicTask", dynamicTask);
        ReflectionTestUtils.setField(service, "redisTemplate", redisTemplate);
        ReflectionTestUtils.setField(service, "vectorTileCatch", vectorTileCatch);

        Extent extent = new Extent();
        extent.setMinLng(109.0);
        extent.setMaxLng(110.0);
        extent.setMinLat(35.0);
        extent.setMaxLat(36.0);

        Map<Integer, Double> zoomParam = new LinkedHashMap<>();
        zoomParam.put(5, 0.25);
        zoomParam.put(3, 1.0);
        zoomParam.put(4, 0.5);

        String previewId = service.drawThin(zoomParam, extent, "WGS84");

        assertTrue(vectorTileCatch.contains(previewId));
        // 框内通道被重新赋层级，最大层级兜底放在最后
        assertEquals(3, inExtent.getMapLevel());
        // 框外通道的旧层级被清空，否则 z=3 时会因为 14 > 3 被过滤掉
        assertNull(outside.getMapLevel());

        byte[] tile = vectorTileCatch.getVectorTile(previewId,
                key(outside.getGbLongitude(), outside.getGbLatitude(), 3));
        assertNotNull(tile);
        assertTrue(featureIds(tile).contains(2L), "outside channel should be visible in preview at z=3");
    }

    @Test
    void shouldRebuildDefaultFromDbAfterReset() {
        CommonGBChannel first = channel(1, 107.17, 26.17, null);
        CommonGBChannel second = channel(2, 115.29, 39.96, null);

        String previewId = "preview-id";
        vectorTileCatch.addSource(previewId, Arrays.asList(channel(3, 109.5, 35.5, 3)));
        vectorTileCatch.addVectorTile(VectorTileCatch.DEFAULT_ID, "stale_key", new byte[]{1});

        CommonGBChannelMapper mapper = mock(CommonGBChannelMapper.class);
        when(mapper.queryAllWithPosition()).thenReturn(Arrays.asList(first, second));

        GbChannelServiceImpl service = new GbChannelServiceImpl();
        ReflectionTestUtils.setField(service, "commonGBChannelMapper", mapper);
        ReflectionTestUtils.setField(service, "vectorTileCatch", vectorTileCatch);

        service.resetLevel();

        assertFalse(vectorTileCatch.contains(previewId));
        assertNull(vectorTileCatch.getVectorTile(VectorTileCatch.DEFAULT_ID, "stale_key"));
        assertTrue(vectorTileCatch.contains(VectorTileCatch.DEFAULT_ID));

        for (CommonGBChannel channel : Arrays.asList(first, second)) {
            for (int z : new int[]{0, 7, 18}) {
                String key = key(channel.getGbLongitude(), channel.getGbLatitude(), z);
                assertNotNull(vectorTileCatch.getVectorTile(VectorTileCatch.DEFAULT_ID, key),
                        "missing gbId=" + channel.getGbId() + ", z=" + z);
            }
        }

        @SuppressWarnings("unchecked")
        DelayQueue<?> delayQueue = (DelayQueue<?>) ReflectionTestUtils.getField(vectorTileCatch, "delayQueue");
        assertTrue(delayQueue.isEmpty(), "DEFAULT should not enter the expiration queue");
    }

    private static Set<Long> featureIds(byte[] tile) throws Exception {
        Set<Long> ids = new HashSet<>();
        for (VectorTileDecoder.Feature feature : new VectorTileDecoder().decode(tile)) {
            Object value = feature.getAttributes().get("gbId");
            if (value instanceof Number) {
                ids.add(((Number) value).longValue());
            }
        }
        return ids;
    }

    private static CommonGBChannel channel(int id, double lon, double lat, Integer mapLevel) {
        CommonGBChannel channel = new CommonGBChannel();
        channel.setGbId(id);
        channel.setGbLongitude(lon);
        channel.setGbLatitude(lat);
        channel.setMapLevel(mapLevel);
        return channel;
    }

    private static String key(double lon, double lat, int z) {
        double[] xy = TileUtils.lonLatToTileXY(lon, lat, z);
        return z + "_" + (int) xy[0] + "_" + (int) xy[1] + "_WGS84";
    }
}
