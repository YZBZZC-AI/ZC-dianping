package com.ld.dianping.dto;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class FeedPushMessage implements Serializable {
    private Long blogId;
    private Long authorId;
}